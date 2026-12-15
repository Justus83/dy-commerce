package com.dycommerce.payments;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@RestController
public class PesapalStorefrontController {
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(8)).build();
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final String key,secret,environment,ipnId,frontendUrl;

    public PesapalStorefrontController(JdbcTemplate jdbc,ObjectMapper mapper,
            @Value("${app.pesapal.subscription-consumer-key:}") String key,
            @Value("${app.pesapal.subscription-consumer-secret:}") String secret,
            @Value("${app.pesapal.environment:SANDBOX}") String environment,
            @Value("${app.pesapal.subscription-ipn-id:}") String ipnId,
            @Value("${app.pesapal.frontend-url:http://localhost:5173}") String frontendUrl){
        this.jdbc=jdbc;this.mapper=mapper;this.key=key;this.secret=secret;this.environment=environment;this.ipnId=ipnId;this.frontendUrl=frontendUrl;
    }

    @PostMapping("/api/storefront/{businessId}/orders/{trackingToken}/pesapal")
    public CheckoutView start(@PathVariable UUID businessId,@PathVariable UUID trackingToken){
        configured();
        Order order=jdbc.query("SELECT o.id,o.branch_id,o.order_number,o.total,o.paid_total,o.status,b.currency,c.name,c.email,c.phone FROM customer_orders o JOIN businesses b ON b.id=o.business_id JOIN customers c ON c.id=o.customer_id WHERE o.business_id=? AND o.storefront_token=? AND b.storefront_enabled=TRUE",(rs,n)->new Order(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getBigDecimal(4),rs.getBigDecimal(5),rs.getString(6),rs.getString(7).trim(),rs.getString(8),rs.getString(9),rs.getString(10)),businessId.toString(),trackingToken.toString()).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Storefront order not found"));
        if(!"OPEN".equals(order.status())||order.paidTotal().compareTo(order.total())>=0)throw new ResponseStatusException(HttpStatus.CONFLICT,"This order is not awaiting payment");
        if(!"KES".equals(order.currency()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Hosted card and digital checkout is currently available for KES orders");
        String reference="DYS"+UUID.randomUUID().toString().replace("-","");
        try{
            String base=apiBase(),token=token(base);
            Map<String,Object> billing=Map.of("phone_number",blank(order.phone())?"0700000000":order.phone(),"email_address",blank(order.email())?"customer@dycommerce.local":order.email(),"country_code","KE","first_name",firstName(order.name()),"last_name",lastName(order.name()));
            Map<String,Object> body=new java.util.LinkedHashMap<>();
            body.put("id",reference);body.put("currency",order.currency());body.put("amount",order.total().subtract(order.paidTotal()));body.put("description","DY Commerce order "+order.orderNumber());
            body.put("callback_url",frontendUrl.replaceAll("/$","")+"/billing/pesapal?reference="+reference);body.put("notification_id",ipnId);body.put("billing_address",billing);body.put("account_number",order.id().toString());
            JsonNode response=post(base+"/api/Transactions/SubmitOrderRequest",token,body);
            String tracking=response.path("order_tracking_id").asString(""),redirect=response.path("redirect_url").asString("");
            if(tracking.isBlank()||redirect.isBlank())throw new IllegalStateException("PesaPal did not return a checkout link");
            jdbc.update("INSERT INTO pesapal_storefront_orders(id,merchant_reference,tracking_id,business_id,order_id,amount,currency,status,redirect_url) VALUES(?,?,?,?,?,?,?,'PENDING',?)",UUID.randomUUID().toString(),reference,tracking,businessId.toString(),order.id().toString(),order.total().subtract(order.paidTotal()),order.currency(),redirect);
            return new CheckoutView(reference,tracking,redirect,"Continue to PesaPal to pay by card or supported digital method.");
        }catch(ResponseStatusException ex){throw ex;}catch(Exception ex){throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"PesaPal could not create the checkout session");}
    }

    @GetMapping("/api/payments/pesapal/storefront-ipn")
    @Transactional
    public Map<String,Object> ipn(@RequestParam String OrderTrackingId,@RequestParam String OrderMerchantReference){
        configured();
        try{
            JsonNode result=getStatus(apiBase(),token(apiBase()),OrderTrackingId);
            String reference=result.path("merchant_reference").asString("");
            int code=result.path("status_code").asInt(0);
            BigDecimal amount=result.path("amount").decimalValue();
            String currency=result.path("currency").asString("").trim();
            String providerRef=result.path("confirmation_code").asString("");
            if(!reference.equals(OrderMerchantReference))throw new ResponseStatusException(HttpStatus.CONFLICT,"PesaPal merchant reference mismatch");
            if(jdbc.queryForObject("SELECT COUNT(*) FROM pesapal_storefront_events WHERE tracking_id=?",Integer.class,OrderTrackingId)>0)return ack(OrderTrackingId,reference);
            StoreOrder target=jdbc.query("SELECT p.id,p.business_id,p.order_id,p.amount,p.currency,p.status,o.branch_id,o.total,o.paid_total,o.status FROM pesapal_storefront_orders p JOIN customer_orders o ON o.id=p.order_id WHERE p.tracking_id=? AND p.merchant_reference=? FOR UPDATE",(rs,n)->new StoreOrder(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getBigDecimal(4),rs.getString(5).trim(),rs.getString(6),UUID.fromString(rs.getString(7)),rs.getBigDecimal(8),rs.getBigDecimal(9),rs.getString(10)),OrderTrackingId,reference).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"PesaPal storefront payment not found"));
            jdbc.update("INSERT INTO pesapal_storefront_events(id,tracking_id,merchant_reference,status_code,amount,currency,confirmation_code) VALUES(?,?,?,?,?,?,?)",UUID.randomUUID().toString(),OrderTrackingId,reference,code,amount,currency,providerRef);
            if(code==1&&amount.compareTo(target.amount())==0&&currency.equalsIgnoreCase(target.currency())){
                if(!"OPEN".equals(target.orderStatus())||target.paidTotal().compareTo(target.total())>=0)throw new ResponseStatusException(HttpStatus.CONFLICT,"The storefront order is no longer awaiting payment");
                BigDecimal paid=target.paidTotal().add(amount).setScale(2,java.math.RoundingMode.HALF_UP);
                if(paid.compareTo(target.total())>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"PesaPal payment exceeds the order balance");
                UUID paymentId=UUID.randomUUID();
                jdbc.update("INSERT INTO payment_transactions(id,business_id,branch_id,order_id,provider,status,amount,currency,phone_number,merchant_request_id,checkout_request_id,provider_receipt,callback_token_hash) VALUES(?,?,?,?,'PESAPAL','SUCCEEDED',?,?,?,?,?,?,?)",paymentId.toString(),target.businessId().toString(),target.branchId().toString(),target.orderId().toString(),amount,currency,"N/A",OrderTrackingId,OrderTrackingId,providerRef,sha256(OrderTrackingId+providerRef));
                jdbc.update("INSERT INTO business_payments(id,business_id,branch_id,payment_type,payment_method,amount,reference_id,external_reference) VALUES(?,?,?,'ORDER','DIGITAL',?,?,?)",UUID.randomUUID().toString(),target.businessId().toString(),target.branchId().toString(),amount,target.orderId().toString(),providerRef);
                jdbc.update("UPDATE customer_orders SET paid_total=? WHERE id=? AND business_id=?",paid,target.orderId().toString(),target.businessId().toString());
                jdbc.update("UPDATE pesapal_storefront_orders SET status='COMPLETED',provider_reference=? WHERE id=?",providerRef,target.id().toString());
            }else if(code==2){
                jdbc.update("UPDATE pesapal_storefront_orders SET status='FAILED' WHERE id=?",target.id().toString());
            }else if(code==1){
                throw new ResponseStatusException(HttpStatus.CONFLICT,"PesaPal payment amount or currency does not match the order");
            }
            return ack(OrderTrackingId,reference);
        }catch(ResponseStatusException ex){throw ex;}catch(Exception ex){throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"PesaPal payment status could not be verified");}
    }

    private JsonNode getStatus(String base,String token,String tracking)throws Exception{String url=base+"/api/Transactions/GetTransactionStatus?orderTrackingId="+URLEncoder.encode(tracking,StandardCharsets.UTF_8);HttpRequest request=HttpRequest.newBuilder(URI.create(url)).timeout(java.time.Duration.ofSeconds(20)).header("Accept","application/json").header("Authorization","Bearer "+token).GET().build();HttpResponse<String> response=HTTP.send(request,HttpResponse.BodyHandlers.ofString());if(response.statusCode()<200||response.statusCode()>=300)throw new IllegalStateException("PesaPal status HTTP "+response.statusCode());return mapper.readTree(response.body());}
    private JsonNode post(String url,String token,Map<String,Object> body)throws Exception{HttpRequest.Builder builder=HttpRequest.newBuilder(URI.create(url)).timeout(java.time.Duration.ofSeconds(20)).header("Accept","application/json").header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));if(token!=null)builder.header("Authorization","Bearer "+token);HttpResponse<String> response=HTTP.send(builder.build(),HttpResponse.BodyHandlers.ofString());if(response.statusCode()<200||response.statusCode()>=300)throw new IllegalStateException("PesaPal order HTTP "+response.statusCode());return mapper.readTree(response.body());}
    private String token(String base)throws Exception{JsonNode response=post(base+"/api/Auth/RequestToken",null,Map.of("consumer_key",key,"consumer_secret",secret));String value=response.path("token").asString("");if(value.isBlank())throw new IllegalStateException("PesaPal token missing");return value;}
    private void configured(){if(blank(key)||blank(secret)||blank(ipnId)||!frontendUrl.startsWith("https://"))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Configure PesaPal credentials, registered IPN ID, and public HTTPS frontend URL");}
    private String apiBase(){return "PRODUCTION".equalsIgnoreCase(environment)?"https://pay.pesapal.com/v3":"https://cybqa.pesapal.com/pesapalv3";}
    private boolean blank(String value){return value==null||value.isBlank();}
    private String firstName(String name){String value=name.trim();return value.contains(" ") ? value.substring(0,value.indexOf(' ')):value;}
    private String lastName(String name){String value=name.trim();return value.contains(" ") ? value.substring(value.lastIndexOf(' ')+1):value;}
    private String sha256(String value){try{return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(Exception ex){throw new IllegalStateException(ex);}}
    private Map<String,Object> ack(String tracking,String reference){return Map.of("orderNotificationType","IPNCHANGE","orderTrackingId",tracking,"orderMerchantReference",reference,"status",200);}
    private record Order(UUID id,UUID branchId,String orderNumber,BigDecimal total,BigDecimal paidTotal,String status,String currency,String name,String email,String phone){}
    private record StoreOrder(UUID id,UUID businessId,UUID orderId,BigDecimal amount,String currency,String status,UUID branchId,BigDecimal total,BigDecimal paidTotal,String orderStatus){}
    public record CheckoutView(String merchantReference,String trackingId,String redirectUrl,String message){}
}
