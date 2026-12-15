package com.dycommerce.website;

import com.dycommerce.notifications.BusinessNotificationService;
import com.dycommerce.audit.BusinessActivityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/sites")
public class PublicWebsiteChatController {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final BusinessNotificationService notifications;
    private final BusinessActivityService activity;

    public PublicWebsiteChatController(JdbcTemplate jdbc, BusinessNotificationService notifications, BusinessActivityService activity) {
        this.jdbc = jdbc;
        this.notifications = notifications;
        this.activity = activity;
    }

    @PostMapping("/{businessId}/{slug}/chat")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ChatSession start(@PathVariable UUID businessId, @PathVariable String slug, @Valid @RequestBody StartChat input) {
        requirePublishedPage(businessId, slug);
        UUID conversationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        String token = token();
        jdbc.update("INSERT INTO business_conversations(id,business_id,channel,contact_name,status,last_inbound_at) VALUES(?,?, 'INTERNAL',?,'ACTIVE',CURRENT_TIMESTAMP(6))",
                conversationId.toString(), businessId.toString(), input.name().trim());
        jdbc.update("INSERT INTO business_conversation_messages(id,conversation_id,direction,sender_type,body) VALUES(?,?,'INBOUND','CUSTOMER',?)",
                UUID.randomUUID().toString(), conversationId.toString(), input.message().trim());
        activity.record(businessId, null, "WEBSITE_CHAT_STARTED", "CONVERSATION", conversationId, "Website chat started by " + input.name().trim());
        jdbc.update("INSERT INTO website_chat_sessions(id,business_id,conversation_id,token_hash,expires_at,last_message_at) VALUES(?,?,?,?,DATE_ADD(CURRENT_TIMESTAMP(6),INTERVAL 24 HOUR),CURRENT_TIMESTAMP(6))",
                sessionId.toString(), businessId.toString(), conversationId.toString(), hash(token));
        notifyStaff(businessId, conversationId, input.name(), input.message());
        return new ChatSession(token, conversationId, Instant.now().plusSeconds(86400));
    }

    @GetMapping("/chat/{token}")
    public ChatHistory messages(@PathVariable String token) {
        Session session = findSession(token);
        List<ChatMessage> messages = jdbc.query("SELECT id,direction,sender_type,body,created_at FROM business_conversation_messages WHERE conversation_id=? AND sender_type IN ('CUSTOMER','STAFF') ORDER BY created_at DESC LIMIT 100",
                (rs, n) -> new ChatMessage(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3), rs.getString(4), rs.getTimestamp(5).toInstant()), session.conversationId().toString());
        java.util.Collections.reverse(messages);
        return new ChatHistory(session.conversationId(), messages, session.expiresAt());
    }

    @PostMapping("/chat/{token}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ChatMessage send(@PathVariable String token, @Valid @RequestBody ChatInput input) {
        Session session = findSession(token);
        int allowed = jdbc.update("UPDATE website_chat_sessions SET last_message_at=CURRENT_TIMESTAMP(6) WHERE id=? AND expires_at>CURRENT_TIMESTAMP(6) AND (last_message_at IS NULL OR last_message_at<=DATE_SUB(CURRENT_TIMESTAMP(6),INTERVAL 2 SECOND))",
                session.sessionId().toString());
        if (allowed == 0) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Please wait a moment before sending another message");
        UUID messageId = UUID.randomUUID();
        jdbc.update("INSERT INTO business_conversation_messages(id,conversation_id,direction,sender_type,body) VALUES(?,?,'INBOUND','CUSTOMER',?)",
                messageId.toString(), session.conversationId().toString(), input.body().trim());
        jdbc.update("UPDATE business_conversations SET last_inbound_at=CURRENT_TIMESTAMP(6),status=CASE WHEN status='PAUSED' THEN status ELSE 'HUMAN' END WHERE id=? AND business_id=?",
                session.conversationId().toString(), session.businessId().toString());
        activity.record(session.businessId(), null, "WEBSITE_CHAT_MESSAGE", "CONVERSATION", session.conversationId(), "New website chat message from " + session.contactName());
        notifyStaff(session.businessId(), session.conversationId(), session.contactName(), input.body());
        return new ChatMessage(messageId, "INBOUND", "CUSTOMER", input.body().trim(), Instant.now());
    }

    private void notifyStaff(UUID businessId, UUID conversationId, String name, String body) {
        UUID branch = jdbc.query("SELECT id FROM business_branches WHERE business_id=? ORDER BY created_at LIMIT 1",
                (rs, n) -> UUID.fromString(rs.getString(1)), businessId.toString()).stream().findFirst().orElse(null);
        if (branch != null) notifications.publish(businessId, branch, "STAFF", "NEW_CUSTOMER_MESSAGE", "New website chat", name + ": " + body.substring(0, Math.min(180, body.length())), conversationId);
    }

    private void requirePublishedPage(UUID businessId, String slug) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM business_websites w JOIN business_web_pages p ON p.business_id=w.business_id WHERE w.business_id=? AND w.enabled=TRUE AND p.slug=? AND p.published=TRUE",
                Integer.class, businessId.toString(), slug.toLowerCase());
        if (count == null || count == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Published page not found");
    }

    private Session findSession(String rawToken) {
        String tokenHash = hash(rawToken);
        return jdbc.query("SELECT s.id,s.business_id,s.conversation_id,c.contact_name,s.expires_at FROM website_chat_sessions s JOIN business_conversations c ON c.id=s.conversation_id AND c.business_id=s.business_id WHERE s.token_hash=? AND s.expires_at>CURRENT_TIMESTAMP(6)",
                (rs, n) -> new Session(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), UUID.fromString(rs.getString(3)), rs.getString(4), rs.getTimestamp(5).toInstant()), tokenHash)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat session has expired"));
    }

    private String token() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException("Could not secure chat session", ex); }
    }

    public record StartChat(@NotBlank @Size(max=120) String name, @NotBlank @Size(max=4000) String message) { }
    public record ChatInput(@NotBlank @Size(max=4000) String body) { }
    public record ChatSession(String token, UUID conversationId, Instant expiresAt) { }
    public record ChatHistory(UUID conversationId, List<ChatMessage> messages, Instant expiresAt) { }
    public record ChatMessage(UUID id, String direction, String senderType, String body, Instant createdAt) { }
    private record Session(UUID sessionId, UUID businessId, UUID conversationId, String contactName, Instant expiresAt) { }
}
