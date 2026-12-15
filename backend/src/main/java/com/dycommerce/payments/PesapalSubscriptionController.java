package com.dycommerce.payments;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** PesaPal API 3 hosted subscription checkout and status-verified recurring IPN handling. */
@RestController
public class PesapalSubscriptionController {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(8)).build();
    private static final DateTimeFormatter PESAPAL_DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final String key, secret, environment, ipnId, publicBaseUrl, frontendUrl;

    public PesapalSubscriptionController(JdbcTemplate jdbc, ObjectMapper mapper,
            @Value("${app.pesapal.subscription-consumer-key:}") String key,
            @Value("${app.pesapal.subscription-consumer-secret:}") String secret,
            @Value("${app.pesapal.environment:SANDBOX}") String environment,
            @Value("${app.pesapal.subscription-ipn-id:}") String ipnId,
            @Value("${app.pesapal.public-base-url:}") String publicBaseUrl,
            @Value("${app.pesapal.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.jdbc = jdbc; this.mapper = mapper; this.key = key; this.secret = secret;
        this.environment = environment; this.ipnId = ipnId; this.publicBaseUrl = publicBaseUrl; this.frontendUrl = frontendUrl;
    }

    @PostMapping("/api/businesses/{businessId}/subscription/invoices/{invoiceId}/pesapal")
    public CheckoutView start(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId, @PathVariable UUID invoiceId,
                              @Valid @RequestBody BillingContact contact) {
        owner(jwt, businessId);
        configured();
        Invoice invoice = jdbc.query("SELECT i.id,i.subscription_id,i.invoice_number,i.amount,i.currency,i.status,s.current_period_end FROM subscription_invoices i JOIN business_subscriptions s ON s.id=i.subscription_id WHERE i.id=? AND i.business_id=?",
                (rs,n)->new Invoice(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getBigDecimal(4),rs.getString(5).trim(),rs.getString(6),rs.getTimestamp(7).toInstant()),invoiceId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Invoice not found"));
        if(!"DUE".equals(invoice.status())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Only due invoices can be paid");
        if(!"KES".equals(invoice.currency())) throw new ResponseStatusException(HttpStatus.CONFLICT,"PesaPal subscription checkout is currently configured for KES invoices");
        String reference="DY"+UUID.randomUUID().toString().replace("-","");
        String base=apiBase();
        try {
            String token=token(base);
            Map<String,Object> billing=Map.of("phone_number",contact.phone().trim(),"email_address",contact.email().trim(),"country_code","KE","first_name",contact.firstName().trim(),"last_name",contact.lastName().trim());
            LocalDate nextCharge=invoice.periodEnd().atZone(ZoneId.of("Africa/Nairobi")).toLocalDate().plusMonths(1);
            Map<String,Object> recurring=Map.of("start_date",PESAPAL_DATE.format(nextCharge),"end_date",PESAPAL_DATE.format(nextCharge.plusYears(5)),"frequency","MONTHLY");
            Map<String,Object> body=new java.util.LinkedHashMap<>(); body.put("id",reference);body.put("currency",invoice.currency());body.put("amount",invoice.amount());body.put("description","DY Commerce subscription "+invoice.number());
            body.put("callback_url",frontendUrl.replaceAll("/$","")+"/billing/pesapal?reference="+reference);body.put("notification_id",ipnId);body.put("billing_address",billing);body.put("account_number",invoice.subscriptionId().toString());body.put("subscription_details",recurring);
            JsonNode response=post(base+"/api/Transactions/SubmitOrderRequest",token,body);
            String tracking=response.path("order_tracking_id").asString("");String redirect=response.path("redirect_url").asString("");
            if(tracking.isBlank()||redirect.isBlank())throw new IllegalStateException("PesaPal did not return a checkout link");
            jdbc.update("INSERT INTO pesapal_subscription_orders(id,merchant_reference,tracking_id,business_id,subscription_id,invoice_id,amount,currency,status,redirect_url) VALUES(?,?,?,?,?,?,?,?,'PENDING',?)",
                    UUID.randomUUID().toString(),reference,tracking,businessId.toString(),invoice.subscriptionId().toString(),invoice.id().toString(),invoice.amount(),invoice.currency(),redirect);
            return new CheckoutView(reference,tracking,redirect,"Continue to PesaPal. You can opt in to monthly automatic card payments on the hosted payment page.");
        } catch(ResponseStatusException ex) { throw ex; }
        catch(Exception ex) { throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"PesaPal could not create the subscription payment session"); }
    }

    @GetMapping("/api/payments/pesapal/subscription-ipn")
    @Transactional
    public Map<String,Object> ipn(@RequestParam String OrderTrackingId,@RequestParam String OrderMerchantReference) {
        configured();
        try {
            JsonNode result=getStatus(apiBase(),token(apiBase()),OrderTrackingId);
            String reference=result.path("merchant_reference").asString("");
            int code=result.path("status_code").asInt(0);
            BigDecimal amount=result.path("amount").decimalValue(); String currency=result.path("currency").asString("").trim(); String providerRef=result.path("confirmation_code").asString("");
            if(!reference.equals(OrderMerchantReference)) throw new ResponseStatusException(HttpStatus.CONFLICT,"PesaPal merchant reference mismatch");
            Integer duplicate=jdbc.queryForObject("SELECT COUNT(*) FROM pesapal_subscription_events WHERE tracking_id=?",Integer.class,OrderTrackingId);
            if(duplicate!=null&&duplicate>0)return ipnAck(OrderTrackingId,OrderMerchantReference);
            List<InvoiceTarget> targets=jdbc.query("SELECT i.id,i.business_id,i.subscription_id,i.amount,i.currency,i.status,s.cancel_at_period_end FROM pesapal_subscription_orders p JOIN subscription_invoices i ON i.id=p.invoice_id JOIN business_subscriptions s ON s.id=i.subscription_id WHERE p.tracking_id=? AND p.merchant_reference=? FOR UPDATE",
                    (rs,n)->new InvoiceTarget(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getBigDecimal(4),rs.getString(5).trim(),rs.getString(6),rs.getBoolean(7)),OrderTrackingId,reference);
            InvoiceTarget target;
            if(targets.isEmpty()) {
                // PesaPal's recurring IPN uses account_number (subscription id) as the merchant reference.
                target=jdbc.query("SELECT i.id,i.business_id,i.subscription_id,i.amount,i.currency,i.status,s.cancel_at_period_end FROM subscription_invoices i JOIN business_subscriptions s ON s.id=i.subscription_id WHERE s.id=? AND i.status='DUE' ORDER BY i.due_at LIMIT 1 FOR UPDATE",
                        (rs,n)->new InvoiceTarget(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getBigDecimal(4),rs.getString(5).trim(),rs.getString(6),rs.getBoolean(7)),reference).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"No due invoice matches this recurring payment"));
            } else target=targets.get(0);
            jdbc.update("INSERT INTO pesapal_subscription_events(id,tracking_id,merchant_reference,status_code,amount,currency,confirmation_code) VALUES(?,?,?,?,?,?,?)",UUID.randomUUID().toString(),OrderTrackingId,reference,code,amount,currency,providerRef);
            if(code==1&&amount.compareTo(target.amount())==0&&currency.equalsIgnoreCase(target.currency())) {
                int paid=jdbc.update("UPDATE subscription_invoices SET status='PAID',paid_at=CURRENT_TIMESTAMP(6),payment_method='PESAPAL',payment_reference=? WHERE id=? AND status='DUE'",providerRef,target.invoiceId().toString());
                if(paid==1) { if(target.cancelAtPeriodEnd())jdbc.update("UPDATE business_subscriptions SET status='EXPIRED',cancel_at_period_end=FALSE WHERE id=?",target.subscriptionId().toString()); else jdbc.update("UPDATE business_subscriptions SET status='ACTIVE',current_period_start=current_period_end,current_period_end=DATE_ADD(current_period_end,INTERVAL 1 MONTH) WHERE id=?",target.subscriptionId().toString()); }
                jdbc.update("UPDATE pesapal_subscription_orders SET status='COMPLETED',provider_reference=? WHERE tracking_id=?",providerRef,OrderTrackingId);
            } else if(code==2) jdbc.update("UPDATE pesapal_subscription_orders SET status='FAILED' WHERE tracking_id=?",OrderTrackingId);
            else if(code==1) throw new ResponseStatusException(HttpStatus.CONFLICT,"PesaPal payment amount or currency does not match the due invoice");
            return ipnAck(OrderTrackingId,OrderMerchantReference);
        } catch(ResponseStatusException ex) { throw ex; }
        catch(Exception ex) { throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"PesaPal payment status could not be verified"); }
    }

    private JsonNode getStatus(String base,String token,String tracking)throws Exception {String url=base+"/api/Transactions/GetTransactionStatus?orderTrackingId="+URLEncoder.encode(tracking,StandardCharsets.UTF_8);HttpRequest req=HttpRequest.newBuilder(URI.create(url)).timeout(java.time.Duration.ofSeconds(20)).header("Accept","application/json").header("Authorization","Bearer "+token).GET().build();HttpResponse<String> res=HTTP.send(req,HttpResponse.BodyHandlers.ofString());if(res.statusCode()<200||res.statusCode()>=300)throw new IllegalStateException("PesaPal status HTTP "+res.statusCode());return mapper.readTree(res.body());}
    private JsonNode post(String url,String token,Map<String,Object> body)throws Exception {HttpRequest.Builder builder=HttpRequest.newBuilder(URI.create(url)).timeout(java.time.Duration.ofSeconds(20)).header("Accept","application/json").header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));if(token!=null)builder.header("Authorization","Bearer "+token);HttpResponse<String> res=HTTP.send(builder.build(),HttpResponse.BodyHandlers.ofString());if(res.statusCode()<200||res.statusCode()>=300)throw new IllegalStateException("PesaPal order HTTP "+res.statusCode());return mapper.readTree(res.body());}
    private String token(String base)throws Exception {JsonNode res=post(base+"/api/Auth/RequestToken",null,Map.of("consumer_key",key,"consumer_secret",secret));String value=res.path("token").asString("");if(value.isBlank())throw new IllegalStateException("PesaPal token missing");return value;}
    private void configured(){if(blank(key)||blank(secret)||blank(ipnId)||blank(publicBaseUrl)||!publicBaseUrl.startsWith("https://"))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Configure PesaPal credentials, registered IPN ID, and public HTTPS base URL");}
    private String apiBase(){return "PRODUCTION".equalsIgnoreCase(environment)?"https://pay.pesapal.com/v3":"https://cybqa.pesapal.com/pesapalv3";}
    private void owner(Jwt jwt,UUID business){Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM business_memberships WHERE business_id=? AND user_id=? AND role='OWNER'",Integer.class,business.toString(),jwt.getSubject());if(count==0)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only the business owner can pay subscription invoices");}
    private boolean blank(String s){return s==null||s.isBlank();}
    private Map<String,Object> ipnAck(String tracking,String reference){return Map.of("orderNotificationType","IPNCHANGE","orderTrackingId",tracking,"orderMerchantReference",reference,"status",200);}
    private record Invoice(UUID id,UUID subscriptionId,String number,BigDecimal amount,String currency,String status,java.time.Instant periodEnd){}
    private record InvoiceTarget(UUID invoiceId,UUID businessId,UUID subscriptionId,BigDecimal amount,String currency,String status,boolean cancelAtPeriodEnd){}
    public record BillingContact(@NotBlank @Size(max=80) String firstName,@NotBlank @Size(max=80) String lastName,@NotBlank @Email @Size(max=254) String email,@NotBlank @Size(max=32) String phone){}
    public record CheckoutView(String merchantReference,String trackingId,String redirectUrl,String message){}
}
