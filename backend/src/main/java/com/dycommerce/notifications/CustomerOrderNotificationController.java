package com.dycommerce.notifications;

import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/customer/notifications")
public class CustomerOrderNotificationController {
    private final JdbcTemplate jdbc;public CustomerOrderNotificationController(JdbcTemplate jdbc){this.jdbc=jdbc;}
    @GetMapping public List<Notification> list(@AuthenticationPrincipal Jwt jwt){return jdbc.query("SELECT id,order_id,business_id,title,body,read_at,created_at FROM customer_order_notifications WHERE user_id=? ORDER BY read_at IS NULL DESC,created_at DESC LIMIT 100",(rs,n)->new Notification(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getString(4),rs.getString(5),rs.getTimestamp(6)==null?null:rs.getTimestamp(6).toInstant(),rs.getTimestamp(7).toInstant()),jwt.getSubject());}
    @PostMapping("/{id}/read") public void read(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){int changed=jdbc.update("UPDATE customer_order_notifications SET read_at=COALESCE(read_at,CURRENT_TIMESTAMP(6)) WHERE id=? AND user_id=?",id.toString(),jwt.getSubject());if(changed==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Notification not found");}
    public record Notification(UUID id,UUID orderId,UUID businessId,String title,String body,Instant readAt,Instant createdAt){}
}
