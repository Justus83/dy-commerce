package com.dycommerce.notifications;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class BusinessNotificationService {
    private final JdbcTemplate jdbc;
    public BusinessNotificationService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void publish(UUID businessId, UUID branchId, String category, String eventType,
                        String title, String body, UUID referenceId) {
        if (!enabled(businessId, category)) return;
        List<UUID> recipients = jdbc.query("SELECT DISTINCT m.user_id FROM business_memberships m LEFT JOIN business_membership_branches mb ON mb.business_id=m.business_id AND mb.user_id=m.user_id AND mb.branch_id=? WHERE m.business_id=? AND m.role IN ('OWNER','ADMINISTRATOR','MANAGER') AND (m.role='OWNER' OR mb.user_id IS NOT NULL)",
                (rs,n)->UUID.fromString(rs.getString(1)),branchId.toString(),businessId.toString());
        for (UUID recipient : recipients) {
            jdbc.update("INSERT IGNORE INTO business_in_app_notifications(id,business_id,branch_id,recipient_user_id,category,event_type,title,body,reference_id) VALUES(?,?,?,?,?,?,?,?,?)",
                    UUID.randomUUID().toString(),businessId.toString(),branchId.toString(),recipient.toString(),category,eventType,title,body,referenceId.toString());
            Boolean emailEnabled=jdbc.query("SELECT email_enabled FROM user_notification_preferences WHERE user_id=?",(rs,n)->rs.getBoolean(1),recipient.toString()).stream().findFirst().orElse(false);
            if(emailEnabled)jdbc.update("INSERT IGNORE INTO notification_email_outbox(id,user_id,business_id,event_type,reference_id,title,body) SELECT ?,?,?,?,?,?,? FROM app_users WHERE id=?",UUID.randomUUID().toString(),recipient.toString(),businessId.toString(),eventType,referenceId.toString(),title,body,recipient.toString());
        }
    }

    private boolean enabled(UUID businessId,String category) {
        List<Boolean> values = jdbc.query("SELECT payment_alerts,expense_alerts,staff_activity_alerts FROM business_notification_settings WHERE business_id=?",
                (rs,n)->switch(category){case "PAYMENT"->rs.getBoolean(1);case "EXPENSE"->rs.getBoolean(2);default->rs.getBoolean(3);},businessId.toString());
        return values.isEmpty() || Boolean.TRUE.equals(values.get(0));
    }
}
