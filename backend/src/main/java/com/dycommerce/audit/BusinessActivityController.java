package com.dycommerce.audit;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/businesses/{businessId}/activity")
public class BusinessActivityController {
    private final JdbcTemplate jdbc;
    public BusinessActivityController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping
    public List<ActivityEvent> recent(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                      @RequestParam(defaultValue="50") int limit) {
        if (jdbc.queryForObject("SELECT COUNT(*) FROM business_memberships WHERE business_id=? AND user_id=?", Integer.class,
                businessId.toString(), jwt.getSubject()) == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Business not found");
        int safeLimit = Math.max(1, Math.min(limit, 100));
        return jdbc.query("SELECT e.id,e.actor_user_id,COALESCE(u.full_name,'Former member'),e.event_type,e.entity_type,e.entity_id,e.summary,e.occurred_at FROM business_activity_events e LEFT JOIN app_users u ON u.id=e.actor_user_id WHERE e.business_id=? ORDER BY e.occurred_at DESC LIMIT " + safeLimit,
                (rs, n) -> new ActivityEvent(UUID.fromString(rs.getString(1)), rs.getString(2) == null ? null : UUID.fromString(rs.getString(2)), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6) == null ? null : UUID.fromString(rs.getString(6)), rs.getString(7), rs.getTimestamp(8).toInstant()), businessId.toString());
    }

    public record ActivityEvent(UUID id, UUID actorId, String actorName, String eventType, String entityType, UUID entityId, String summary, Instant occurredAt) { }
}
