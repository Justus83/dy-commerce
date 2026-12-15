package com.dycommerce.notifications;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class CustomerOrderNotificationService {
    private final JdbcTemplate jdbc;
    public CustomerOrderNotificationService(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public void publish(UUID businessId,UUID orderId,String title,String body){UUID user=jdbc.query("SELECT c.account_user_id FROM customer_orders o JOIN customers c ON c.id=o.customer_id AND c.business_id=o.business_id WHERE o.id=? AND o.business_id=? AND c.account_user_id IS NOT NULL",(rs,n)->UUID.fromString(rs.getString(1)),orderId.toString(),businessId.toString()).stream().findFirst().orElse(null);if(user==null)return;UUID notification=UUID.randomUUID();jdbc.update("INSERT INTO customer_order_notifications(id,user_id,order_id,business_id,title,body) VALUES(?,?,?,?,?,?)",notification.toString(),user.toString(),orderId.toString(),businessId.toString(),title,body);Boolean email=jdbc.query("SELECT email_enabled FROM user_notification_preferences WHERE user_id=?",(rs,n)->rs.getBoolean(1),user.toString()).stream().findFirst().orElse(false);if(email){String event=title.toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9]+","_");jdbc.update("INSERT IGNORE INTO notification_email_outbox(id,user_id,business_id,event_type,reference_id,title,body) VALUES(?,?,?,?,?,?,?)",UUID.randomUUID().toString(),user.toString(),businessId.toString(),event+"_"+notification.toString().substring(0,8),orderId.toString(),title,body);}}
}
