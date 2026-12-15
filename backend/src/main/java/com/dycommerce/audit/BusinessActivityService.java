package com.dycommerce.audit;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class BusinessActivityService {
    private final JdbcTemplate jdbc;
    public BusinessActivityService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void record(UUID businessId, UUID actorId, String eventType, String entityType, UUID entityId, String summary) {
        String safeSummary = summary == null ? eventType : summary.trim();
        if (safeSummary.length() > 500) safeSummary = safeSummary.substring(0, 500);
        jdbc.update("INSERT INTO business_activity_events(id,business_id,actor_user_id,event_type,entity_type,entity_id,summary) VALUES(?,?,?,?,?,?,?)",
                UUID.randomUUID().toString(), businessId.toString(), actorId == null ? null : actorId.toString(), eventType, entityType,
                entityId == null ? null : entityId.toString(), safeSummary);
    }
}
