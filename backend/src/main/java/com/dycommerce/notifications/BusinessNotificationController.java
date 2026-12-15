package com.dycommerce.notifications;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/businesses/{businessId}")
public class BusinessNotificationController {
    private final JdbcTemplate jdbc;
    public BusinessNotificationController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping("/notification-settings")
    public NotificationSettings settings(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId) {
        requireRole(jwt,businessId,true);
        return jdbc.query("SELECT payment_alerts,expense_alerts,staff_activity_alerts FROM business_notification_settings WHERE business_id=?",
                (rs,n)->new NotificationSettings(rs.getBoolean(1),rs.getBoolean(2),rs.getBoolean(3)),businessId.toString()).stream().findFirst().orElse(new NotificationSettings(true,true,true));
    }

    @PutMapping("/notification-settings")
    @Transactional
    public NotificationSettings saveSettings(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@Valid @RequestBody NotificationSettings input) {
        UUID user=UUID.fromString(jwt.getSubject());requireRole(jwt,businessId,true);
        jdbc.update("INSERT INTO business_notification_settings(business_id,payment_alerts,expense_alerts,staff_activity_alerts,updated_by) VALUES(?,?,?,?,?) ON DUPLICATE KEY UPDATE payment_alerts=VALUES(payment_alerts),expense_alerts=VALUES(expense_alerts),staff_activity_alerts=VALUES(staff_activity_alerts),updated_by=VALUES(updated_by)",businessId.toString(),input.paymentAlerts(),input.expenseAlerts(),input.staffActivityAlerts(),user.toString());
        return input;
    }

    @GetMapping("/notification-events")
    public List<NotificationView> inbox(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId) {
        UUID user=UUID.fromString(jwt.getSubject());requireRole(jwt,businessId,false);
        return jdbc.query("SELECT n.id,n.branch_id,b.name,n.category,n.event_type,n.title,n.body,n.reference_id,n.read_at,n.created_at FROM business_in_app_notifications n JOIN business_branches b ON b.id=n.branch_id AND b.business_id=n.business_id WHERE n.business_id=? AND n.recipient_user_id=? AND (EXISTS(SELECT 1 FROM business_memberships m WHERE m.business_id=n.business_id AND m.user_id=? AND m.role='OWNER') OR EXISTS(SELECT 1 FROM business_membership_branches mb WHERE mb.business_id=n.business_id AND mb.branch_id=n.branch_id AND mb.user_id=?)) ORDER BY n.read_at IS NULL DESC,n.created_at DESC LIMIT 50",
                (rs,n)->new NotificationView(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6),rs.getString(7),UUID.fromString(rs.getString(8)),rs.getTimestamp(9)==null?null:rs.getTimestamp(9).toInstant(),rs.getTimestamp(10).toInstant()),businessId.toString(),user.toString(),user.toString(),user.toString());
    }

    @PostMapping("/notification-events/{notificationId}/read")
    public void markRead(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable UUID notificationId) {
        UUID user=UUID.fromString(jwt.getSubject());requireRole(jwt,businessId,false);
        int updated=jdbc.update("UPDATE business_in_app_notifications SET read_at=COALESCE(read_at,CURRENT_TIMESTAMP(6)) WHERE id=? AND business_id=? AND recipient_user_id=? AND (EXISTS(SELECT 1 FROM business_memberships m WHERE m.business_id=? AND m.user_id=? AND m.role='OWNER') OR EXISTS(SELECT 1 FROM business_membership_branches mb WHERE mb.business_id=? AND mb.branch_id=business_in_app_notifications.branch_id AND mb.user_id=?))",notificationId.toString(),businessId.toString(),user.toString(),businessId.toString(),user.toString(),businessId.toString(),user.toString());
        if(updated==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Notification not found");
    }

    @PostMapping("/notification-events/read-all")
    public int markAllRead(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId) {
        UUID user=UUID.fromString(jwt.getSubject());requireRole(jwt,businessId,false);
        return jdbc.update("UPDATE business_in_app_notifications SET read_at=CURRENT_TIMESTAMP(6) WHERE business_id=? AND recipient_user_id=? AND read_at IS NULL AND (EXISTS(SELECT 1 FROM business_memberships m WHERE m.business_id=? AND m.user_id=? AND m.role='OWNER') OR EXISTS(SELECT 1 FROM business_membership_branches mb WHERE mb.business_id=? AND mb.branch_id=business_in_app_notifications.branch_id AND mb.user_id=?))",businessId.toString(),user.toString(),businessId.toString(),user.toString(),businessId.toString(),user.toString());
    }

    private String requireRole(Jwt jwt,UUID businessId,boolean ownerOnly) {
        String role=jdbc.query("SELECT role FROM business_memberships WHERE business_id=? AND user_id=?",(rs,n)->rs.getString(1),businessId.toString(),jwt.getSubject()).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Business not found"));
        if(ownerOnly&& !"OWNER".equals(role))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only the owner can change notification settings");
        if(!ownerOnly&&!List.of("OWNER","ADMINISTRATOR","MANAGER").contains(role))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only an owner, administrator or manager can view business notifications");
        return role;
    }

    public record NotificationSettings(@NotNull Boolean paymentAlerts,@NotNull Boolean expenseAlerts,@NotNull Boolean staffActivityAlerts){}
    public record NotificationView(UUID id,UUID branchId,String branchName,String category,String eventType,String title,String body,UUID referenceId,Instant readAt,Instant createdAt){}
}
