package com.dycommerce.storefront;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/customer")
public class CustomerAccountController {
    private final JdbcTemplate jdbc;private final ObjectMapper mapper;
    public CustomerAccountController(JdbcTemplate jdbc,ObjectMapper mapper){this.jdbc=jdbc;this.mapper=mapper;}

    @GetMapping("/account")
    public Account account(@AuthenticationPrincipal Jwt jwt){String id=jwt.getSubject();return jdbc.query("SELECT u.full_name,u.email,p.preferred_currency,p.preferred_categories_json,p.communication_preferences_json FROM app_users u LEFT JOIN customer_account_preferences p ON p.user_id=u.id WHERE u.id=?",(rs,n)->new Account(rs.getString(1),rs.getString(2),rs.getString(3),json(rs.getString(4)),json(rs.getString(5))),id).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Account not found"));}

    @PutMapping("/account/preferences")
    public Account savePreferences(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Preferences input){try{jdbc.update("INSERT INTO customer_account_preferences(user_id,preferred_currency,preferred_categories_json,communication_preferences_json) VALUES(?,?,CAST(? AS JSON),CAST(? AS JSON)) ON DUPLICATE KEY UPDATE preferred_currency=VALUES(preferred_currency),preferred_categories_json=VALUES(preferred_categories_json),communication_preferences_json=VALUES(communication_preferences_json)",jwt.getSubject(),input.preferredCurrency()==null?null:input.preferredCurrency().toUpperCase(),mapper.writeValueAsString(input.preferredCategories()),mapper.writeValueAsString(input.communicationPreferences()));}catch(Exception ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Customer preferences could not be saved");}return account(jwt);}

    @GetMapping("/orders")
    public List<CustomerOrder> orders(@AuthenticationPrincipal Jwt jwt){return jdbc.query("SELECT o.id,o.business_id,b.name,o.order_number,o.status,o.total,b.currency,o.created_at FROM customer_orders o JOIN customers c ON c.id=o.customer_id AND c.business_id=o.business_id JOIN businesses b ON b.id=o.business_id WHERE c.account_user_id=? ORDER BY o.created_at DESC LIMIT 100",(rs,n)->new CustomerOrder(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getString(5),rs.getBigDecimal(6),rs.getString(7).trim(),rs.getTimestamp(8).toInstant()),jwt.getSubject());}

    @GetMapping("/orders/{orderId}")
    public CustomerOrderDetail order(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID orderId){CustomerOrder order=jdbc.query("SELECT o.id,o.business_id,b.name,o.order_number,o.status,o.total,b.currency,o.created_at FROM customer_orders o JOIN customers c ON c.id=o.customer_id AND c.business_id=o.business_id JOIN businesses b ON b.id=o.business_id WHERE c.account_user_id=? AND o.id=?",(rs,n)->new CustomerOrder(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getString(5),rs.getBigDecimal(6),rs.getString(7).trim(),rs.getTimestamp(8).toInstant()),jwt.getSubject(),orderId.toString()).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Order not found"));List<OrderLine> lines=jdbc.query("SELECT p.name,v.name,i.quantity,i.unit_price,i.line_total FROM customer_order_items i JOIN inventory_variants v ON v.id=i.variant_id AND v.business_id=i.business_id JOIN inventory_products p ON p.id=v.product_id AND p.business_id=v.business_id WHERE i.order_id=? AND i.business_id=?",(rs,n)->new OrderLine(rs.getString(1),rs.getString(2),rs.getBigDecimal(3),rs.getBigDecimal(4),rs.getBigDecimal(5)),order.id().toString(),order.businessId().toString());return new CustomerOrderDetail(order,lines);}

    private Object json(String value){try{return value==null?List.of():mapper.readValue(value,Object.class);}catch(Exception e){return List.of();}}
    public record Preferences(@Size(min=3,max=3) String preferredCurrency,@Size(max=20) List<@Size(max=80) String> preferredCategories,@NotNull java.util.Map<@Size(max=60) String,@Size(max=400) String> communicationPreferences){public Preferences{if(preferredCategories==null)preferredCategories=List.of();if(communicationPreferences==null)communicationPreferences=java.util.Map.of();}}
    public record Account(String fullName,String email,String preferredCurrency,Object preferredCategories,Object communicationPreferences){}
    public record CustomerOrder(UUID id,UUID businessId,String businessName,String orderNumber,String status,java.math.BigDecimal total,String currency,Instant createdAt){}
    public record OrderLine(String product,String variant,java.math.BigDecimal quantity,java.math.BigDecimal unitPrice,java.math.BigDecimal total){}
    public record CustomerOrderDetail(CustomerOrder order,List<OrderLine> lines){}
}
