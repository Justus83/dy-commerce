package com.dycommerce.subscriptions;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.sql.Timestamp;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequestMapping("/api/businesses/{businessId}")
public class SubscriptionController {
    private final JdbcTemplate jdbc;
    private final BusinessUsageService usageService;
    public SubscriptionController(JdbcTemplate jdbc,BusinessUsageService usageService){this.jdbc=jdbc;this.usageService=usageService;}
    @GetMapping("/subscription")
    public BusinessPlan subscription(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId){member(jwt,businessId);return jdbc.query("SELECT p.code,p.name,p.monthly_price,p.currency,s.status,s.current_period_start,s.current_period_end,s.cancel_at_period_end FROM business_subscriptions s JOIN subscription_plans p ON p.id=s.plan_id WHERE s.business_id=?",(rs,n)->new BusinessPlan(rs.getString(1),rs.getString(2),rs.getBigDecimal(3),rs.getString(4).trim(),rs.getString(5),rs.getTimestamp(6).toInstant(),rs.getTimestamp(7).toInstant(),rs.getBoolean(8)),businessId.toString()).stream().findFirst().orElse(null);}
    @GetMapping("/usage")
    public List<Usage> usage(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId){String role=member(jwt,businessId);if(List.of("CASHIER","SALESPERSON").contains(role))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only a business owner or manager can view usage");Timestamp start=usageService.periodStart(businessId);return jdbc.query("SELECT usage_type,COALESCE(SUM(quantity),0),MAX(recorded_at) FROM business_usage_events WHERE business_id=? AND recorded_at>=? GROUP BY usage_type ORDER BY usage_type",(rs,n)->new Usage(rs.getString(1),rs.getLong(2),rs.getTimestamp(3)==null?null:rs.getTimestamp(3).toInstant()),businessId.toString(),start);}
    @PostMapping("/usage/ai-tokens")
    @Transactional
    public Usage recordAiTokens(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@Valid @RequestBody AiUsage input){String role=member(jwt,businessId);if(List.of("CASHIER","SALESPERSON").contains(role))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only a business owner or manager can record AI usage");String reference=input.referenceId()==null?UUID.randomUUID().toString():input.referenceId();usageService.recordAiTokens(businessId,input.tokens(),reference);return new Usage("AI_TOKENS",jdbc.queryForObject("SELECT COALESCE(SUM(quantity),0) FROM business_usage_events WHERE business_id=? AND usage_type='AI_TOKENS' AND recorded_at>=?",Long.class,businessId.toString(),usageService.periodStart(businessId)),Instant.now());}
    @GetMapping("/subscription/invoices") public List<Invoice> invoices(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId){member(jwt,businessId);return jdbc.query("SELECT id,invoice_number,amount,currency,status,due_at,paid_at,payment_method,payment_reference FROM subscription_invoices WHERE business_id=? ORDER BY created_at DESC LIMIT 100",(rs,n)->new Invoice(UUID.fromString(rs.getString(1)),rs.getString(2),rs.getBigDecimal(3),rs.getString(4).trim(),rs.getString(5),rs.getTimestamp(6).toInstant(),rs.getTimestamp(7)==null?null:rs.getTimestamp(7).toInstant(),rs.getString(8),rs.getString(9)),businessId.toString());}
    @PutMapping("/subscription/cancel") public BusinessPlan cancel(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId){owner(jwt,businessId);jdbc.update("UPDATE business_subscriptions SET cancel_at_period_end=TRUE WHERE business_id=? AND status IN ('TRIALING','ACTIVE','PAST_DUE')",businessId.toString());return subscription(jwt,businessId);}
    @PutMapping("/subscription/resume") public BusinessPlan resume(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId){owner(jwt,businessId);jdbc.update("UPDATE business_subscriptions SET cancel_at_period_end=FALSE WHERE business_id=? AND status IN ('TRIALING','ACTIVE','PAST_DUE')",businessId.toString());return subscription(jwt,businessId);}
    private void owner(Jwt jwt,UUID business){if(!"OWNER".equals(member(jwt,business)))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only the business owner can change subscription settings");}
    private String member(Jwt jwt,UUID business){return jdbc.query("SELECT role FROM business_memberships WHERE business_id=? AND user_id=?",(rs,n)->rs.getString(1),business.toString(),jwt.getSubject()).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Business not found"));}
    public record BusinessPlan(String code,String name,BigDecimal monthlyPrice,String currency,String status,Instant periodStart,Instant periodEnd,boolean cancelAtPeriodEnd){}
    public record Usage(String type,long quantity,Instant lastUsedAt){}
    public record Invoice(UUID id,String invoiceNumber,BigDecimal amount,String currency,String status,Instant dueAt,Instant paidAt,String paymentMethod,String paymentReference){}
    public record AiUsage(@Min(1) long tokens,@Size(max=160) String referenceId){}
}
