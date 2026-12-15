package com.dycommerce.payments;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Receives Pesapal Sabi terminal notifications and verifies them with Pesapal before recording settlement. */
@RestController
public class PesapalPosNotificationController {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(8)).build();
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final String consumerKey;
    private final String consumerSecret;
    private final String verificationApiKey;

    public PesapalPosNotificationController(JdbcTemplate jdbc, ObjectMapper mapper,
            @Value("${app.pesapal.pos-consumer-key:}") String consumerKey,
            @Value("${app.pesapal.pos-consumer-secret:}") String consumerSecret,
            @Value("${app.pesapal.pos-verification-api-key:}") String verificationApiKey) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.consumerKey = consumerKey;
        this.consumerSecret = consumerSecret;
        this.verificationApiKey = verificationApiKey;
    }

    @PostMapping("/api/payments/pesapal/pos-notification")
    @Transactional
    public Map<String, String> notification(
            @RequestHeader(value = "Consumerkey", required = false) String key,
            @RequestHeader(value = "Consumersecret", required = false) String secret,
            @RequestBody TerminalNotification notification) {
        if (blank(consumerKey) || blank(consumerSecret) || blank(verificationApiKey))
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Pesapal terminal verification is not configured");
        if (!constantTimeEquals(consumerKey, key) || !constantTimeEquals(consumerSecret, secret))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid terminal notification credentials");
        if (notification == null || notification.id() <= 0 || notification.amount() == null || blank(notification.currency()) || blank(notification.confirmation_code()) || blank(notification.merchant_reference()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Terminal confirmation code and merchant reference are required");

        JsonNode verified = verify(notification.confirmation_code());
        BigDecimal amount = verified.path("amount").decimalValue();
        String currency = verified.path("currency").asString("").trim().toUpperCase(java.util.Locale.ROOT);
        String reference = verified.path("merchant_ref").asString("");
        String confirmation = verified.path("confirmation_code").asString("");
        String option = verified.path("payment_option").asString("TERMINAL");
        boolean completed = verified.path("status").asInt(-1) == 1
                && verified.path("posting_status").asInt(-1) == 0
                && "completed".equalsIgnoreCase(verified.path("status_description").asString(""));
        if (!completed || !reference.equals(notification.merchant_reference()) || !confirmation.equals(notification.confirmation_code())
                || amount.compareTo(notification.amount()) != 0 || !currency.equals(notification.currency().trim().toUpperCase(java.util.Locale.ROOT)))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pesapal verification did not match the terminal notification");

        java.util.List<Sale> matches = jdbc.query("SELECT s.id,s.business_id,s.branch_id,s.total,b.currency,s.payment_method FROM sales s JOIN businesses b ON b.id=s.business_id JOIN business_payments bp ON bp.business_id=s.business_id AND bp.reference_id=s.id WHERE bp.external_reference=? AND bp.payment_type='SALE'",
                (rs, n) -> new Sale(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), UUID.fromString(rs.getString(3)), rs.getBigDecimal(4), rs.getString(5).trim(), rs.getString(6)), reference);
        if (matches.size() != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Matching sale was not found or its payment reference is ambiguous");
        Sale sale = matches.get(0);
        if (!java.util.List.of("CARD", "DIGITAL").contains(sale.paymentMethod()) || sale.total().compareTo(amount) != 0 || !sale.currency().equals(currency))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Verified terminal payment does not match an eligible sale");
        Integer existingTransaction = jdbc.queryForObject("SELECT COUNT(*) FROM pesapal_pos_settlements WHERE provider_transaction_id=? AND sale_id=?", Integer.class, notification.id(), sale.id().toString());
        if (existingTransaction != null && existingTransaction > 0) return Map.of("status", "200", "message", "Already recorded");
        Integer existingSale = jdbc.queryForObject("SELECT COUNT(*) FROM pesapal_pos_settlements WHERE sale_id=?", Integer.class, sale.id().toString());
        if (existingSale != null && existingSale > 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "This sale already has a verified terminal settlement");
        jdbc.update("INSERT INTO pesapal_pos_settlements(id,provider_transaction_id,confirmation_code,merchant_reference,business_id,branch_id,sale_id,amount,currency,payment_option) VALUES(?,?,?,?,?,?,?,?,?,?)",
                UUID.randomUUID().toString(), notification.id(), confirmation, reference, sale.businessId().toString(), sale.branchId().toString(), sale.id().toString(), amount, currency, option);
        jdbc.update("UPDATE business_payments SET external_reference=? WHERE business_id=? AND reference_id=? AND payment_type='SALE' AND payment_method=?",
                confirmation, sale.businessId().toString(), sale.id().toString(), sale.paymentMethod());
        return Map.of("status", "200", "message", "Verified and recorded");
    }

    private JsonNode verify(String confirmation) {
        try {
            String body = mapper.writeValueAsString(Map.of("confirmation_code", confirmation));
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://ext.pesapal.com/api/transactions/verifytransaction"))
                    .timeout(java.time.Duration.ofSeconds(20)).header("Content-Type", "application/json")
                    .header("APIKey", verificationApiKey).POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IllegalStateException("Pesapal returned HTTP " + response.statusCode());
            return mapper.readTree(response.body());
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Pesapal could not verify this terminal transaction");
        }
    }

    private boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) return false;
        return java.security.MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }
    private boolean blank(String value) { return value == null || value.isBlank(); }
    private record Sale(UUID id, UUID businessId, UUID branchId, BigDecimal total, String currency, String paymentMethod) {}
    public record TerminalNotification(long id, String first_name, String last_name, String phone, BigDecimal amount,
            String payment_option, String transaction_date, String currency, String merchant_reference, String confirmation_code) {}
}
