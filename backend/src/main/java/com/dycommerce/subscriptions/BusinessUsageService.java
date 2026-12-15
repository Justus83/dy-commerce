package com.dycommerce.subscriptions;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BusinessUsageService {
    private final JdbcTemplate jdbc;
    public BusinessUsageService(JdbcTemplate jdbc){this.jdbc=jdbc;}
    @Transactional
    public void reserveAiTokens(UUID businessId,long estimate,String reference){record(businessId,estimate,reference);}
    @Transactional
    public void settleAiTokens(UUID businessId,long actual,String reference){
        long reserved=jdbc.query("SELECT quantity FROM business_usage_events WHERE business_id=? AND usage_type='AI_TOKENS' AND reference_id=? FOR UPDATE",(rs,n)->rs.getLong(1),businessId.toString(),reference).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"AI usage reservation not found"));
        if(actual>reserved){long extra=actual-reserved;long limit=limit(businessId);if(limit>=0&&used(businessId)+extra>limit)throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"AI response exceeded this business's remaining token allowance");}
        jdbc.update("UPDATE business_usage_events SET quantity=? WHERE business_id=? AND usage_type='AI_TOKENS' AND reference_id=?",actual,businessId.toString(),reference);
    }
    @Transactional
    public void cancelAiTokens(UUID businessId,String reference){jdbc.update("DELETE FROM business_usage_events WHERE business_id=? AND usage_type='AI_TOKENS' AND reference_id=?",businessId.toString(),reference);}
    @Transactional
    public void recordAiTokens(UUID businessId,long tokens,String reference){record(businessId,tokens,reference);}
    private void record(UUID businessId,long tokens,String reference){if(tokens<=0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Token usage must be positive");long limit=limit(businessId);if(limit>=0&&used(businessId)+tokens>limit)throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"The business AI usage limit has been reached");jdbc.update("INSERT INTO business_usage_events(id,business_id,usage_type,quantity,reference_id) VALUES(?,?,'AI_TOKENS',?,?)",UUID.randomUUID().toString(),businessId.toString(),tokens,reference);}
    private long limit(UUID businessId){return jdbc.query("SELECT p.monthly_ai_tokens FROM business_subscriptions s JOIN subscription_plans p ON p.id=s.plan_id WHERE s.business_id=? FOR UPDATE",(rs,n)->{Long value=(Long)rs.getObject(1);return value==null?-1L:value;},businessId.toString()).stream().findFirst().orElse(-1L);}
    private long used(UUID businessId){Timestamp start=periodStart(businessId);return jdbc.queryForObject("SELECT COALESCE(SUM(quantity),0) FROM business_usage_events WHERE business_id=? AND usage_type='AI_TOKENS' AND recorded_at>=?",Long.class,businessId.toString(),start);}
    public Timestamp periodStart(UUID businessId){return jdbc.query("SELECT current_period_start FROM business_subscriptions WHERE business_id=?",(rs,n)->rs.getTimestamp(1),businessId.toString()).stream().findFirst().orElseGet(()->Timestamp.valueOf(LocalDate.now().withDayOfMonth(1).atStartOfDay()));}
}
