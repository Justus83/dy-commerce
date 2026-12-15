package com.dycommerce.subscriptions;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecurringInvoiceScheduler {
    private final JdbcTemplate jdbc;
    public RecurringInvoiceScheduler(JdbcTemplate jdbc){this.jdbc=jdbc;}
    @Scheduled(cron="0 10 1 * * *",zone="UTC") @Transactional
    public void createDueInvoices(){List<Renewal> rows=jdbc.query("SELECT s.id,s.business_id,p.monthly_price,p.currency,s.current_period_end,s.cancel_at_period_end FROM business_subscriptions s JOIN subscription_plans p ON p.id=s.plan_id WHERE s.status IN ('ACTIVE','TRIALING','PAST_DUE') AND s.current_period_end<=CURRENT_TIMESTAMP(6) AND NOT EXISTS(SELECT 1 FROM subscription_invoices i WHERE i.subscription_id=s.id AND i.due_at=s.current_period_end AND i.status IN ('DUE','PAID'))",(rs,n)->new Renewal(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getBigDecimal(3),rs.getString(4).trim(),rs.getTimestamp(5).toInstant(),rs.getBoolean(6)));
        for(Renewal row:rows){if(row.cancelAtPeriodEnd()){jdbc.update("UPDATE business_subscriptions SET status='EXPIRED' WHERE id=? AND cancel_at_period_end=TRUE",row.subscriptionId().toString());continue;}String invoice="SUB-"+row.subscriptionId().toString().substring(0,8).toUpperCase(Locale.ROOT)+"-"+row.periodEnd().getEpochSecond();jdbc.update("INSERT IGNORE INTO subscription_invoices(id,business_id,subscription_id,invoice_number,amount,currency,status,due_at) VALUES(?,?,?,?,?,?,'DUE',?)",UUID.randomUUID().toString(),row.businessId().toString(),row.subscriptionId().toString(),invoice,row.amount(),row.currency(),Timestamp.from(row.periodEnd()));}
        jdbc.update("UPDATE business_subscriptions s SET s.status='PAST_DUE' WHERE s.status IN ('ACTIVE','TRIALING') AND s.current_period_end<=DATE_SUB(CURRENT_TIMESTAMP(6),INTERVAL 7 DAY) AND EXISTS(SELECT 1 FROM subscription_invoices i WHERE i.subscription_id=s.id AND i.due_at=s.current_period_end AND i.status='DUE')");}
    private record Renewal(UUID subscriptionId,UUID businessId,java.math.BigDecimal amount,String currency,Instant periodEnd,boolean cancelAtPeriodEnd){}
}
