package com.dycommerce.notifications;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class LowStockAlertScheduler {
    private final JdbcTemplate jdbc;
    private final BusinessNotificationService notifications;

    public LowStockAlertScheduler(JdbcTemplate jdbc, BusinessNotificationService notifications) {
        this.jdbc = jdbc;
        this.notifications = notifications;
    }

    @Scheduled(fixedDelayString = "${notifications.low-stock-poll-ms:300000}")
    public void scan() {
        List<LowStock> low = jdbc.query("SELECT bs.business_id,bs.branch_id,bs.variant_id,p.name,v.name,b.name,bs.quantity,v.low_stock_level FROM branch_stock bs JOIN business_branches b ON b.id=bs.branch_id AND b.business_id=bs.business_id JOIN inventory_variants v ON v.id=bs.variant_id AND v.business_id=bs.business_id JOIN inventory_products p ON p.id=v.product_id AND p.business_id=bs.business_id WHERE bs.quantity<=v.low_stock_level",
                (rs,n)->new LowStock(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getString(4),rs.getString(5),rs.getString(6),rs.getBigDecimal(7).stripTrailingZeros().toPlainString(),rs.getBigDecimal(8).stripTrailingZeros().toPlainString()));
        Set<String> currentlyLow = new HashSet<>();
        for (LowStock item : low) {
            String key = item.businessId()+":"+item.branchId()+":"+item.variantId();
            currentlyLow.add(key);
            Boolean active = jdbc.query("SELECT alert_active FROM business_low_stock_alert_state WHERE business_id=? AND branch_id=? AND variant_id=?",
                    (rs,n)->rs.getBoolean(1),item.businessId().toString(),item.branchId().toString(),item.variantId().toString()).stream().findFirst().orElse(false);
            if (!active) {
                UUID ref = UUID.randomUUID();
                jdbc.update("INSERT INTO business_low_stock_alert_state(business_id,branch_id,variant_id,alert_active,alert_reference_id) VALUES(?,?,?,TRUE,?) ON DUPLICATE KEY UPDATE alert_active=TRUE,alert_reference_id=VALUES(alert_reference_id)",item.businessId().toString(),item.branchId().toString(),item.variantId().toString(),ref.toString());
                notifications.publish(item.businessId(),item.branchId(),"LOW_STOCK","LOW_STOCK_ALERT", "Low stock: "+item.product()+" · "+item.variant(), item.branch()+": "+item.quantity()+" left; threshold "+item.threshold()+".", ref);
            }
        }
        jdbc.update("UPDATE business_low_stock_alert_state SET alert_active=FALSE WHERE alert_active=TRUE AND NOT EXISTS (SELECT 1 FROM branch_stock bs JOIN inventory_variants v ON v.id=bs.variant_id AND v.business_id=bs.business_id WHERE bs.business_id=business_low_stock_alert_state.business_id AND bs.branch_id=business_low_stock_alert_state.branch_id AND bs.variant_id=business_low_stock_alert_state.variant_id AND bs.quantity<=v.low_stock_level)");
    }

    private record LowStock(UUID businessId, UUID branchId, UUID variantId, String product, String variant,
                            String branch, String quantity, String threshold) {}
}
