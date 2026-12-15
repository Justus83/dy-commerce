package com.dycommerce.storefront;

import com.dycommerce.audit.BusinessActivityService;
import com.dycommerce.notifications.BusinessNotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class StorefrontChatController {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final BusinessNotificationService notifications;
    private final BusinessActivityService activity;

    public StorefrontChatController(JdbcTemplate jdbc, BusinessNotificationService notifications, BusinessActivityService activity) {
        this.jdbc=jdbc; this.notifications=notifications; this.activity=activity;
    }

    @PostMapping("/api/storefront/{businessId}/chat")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public StartedChat start(@PathVariable UUID businessId, @Valid @RequestBody StartChat input) {
        Integer enabled=jdbc.queryForObject("SELECT COUNT(*) FROM businesses WHERE id=? AND storefront_enabled=TRUE AND platform_status='ACTIVE'",Integer.class,businessId.toString());
        if(enabled==null||enabled==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Storefront not found");
        UUID conversation=UUID.randomUUID(),session=UUID.randomUUID();String token=token();
        jdbc.update("INSERT INTO business_conversations(id,business_id,channel,contact_name,status,last_inbound_at) VALUES(?,?, 'INTERNAL',?,'ACTIVE',CURRENT_TIMESTAMP(6))",conversation.toString(),businessId.toString(),input.name().trim());
        jdbc.update("INSERT INTO business_conversation_messages(id,conversation_id,direction,sender_type,body) VALUES(?,?,'INBOUND','CUSTOMER',?)",UUID.randomUUID().toString(),conversation.toString(),input.message().trim());
        jdbc.update("INSERT INTO website_chat_sessions(id,business_id,conversation_id,token_hash,expires_at,last_message_at) VALUES(?,?,?,?,DATE_ADD(CURRENT_TIMESTAMP(6),INTERVAL 24 HOUR),CURRENT_TIMESTAMP(6))",session.toString(),businessId.toString(),conversation.toString(),hash(token));
        activity.record(businessId,null,"STOREFRONT_CHAT_STARTED","CONVERSATION",conversation,"Storefront question from "+input.name().trim());
        UUID branch=jdbc.query("SELECT id FROM business_branches WHERE business_id=? ORDER BY created_at LIMIT 1",(rs,n)->UUID.fromString(rs.getString(1)),businessId.toString()).stream().findFirst().orElse(null);
        if(branch!=null)notifications.publish(businessId,branch,"STAFF","NEW_CUSTOMER_MESSAGE","New store question",input.name().trim()+": "+input.message().trim().substring(0,Math.min(180,input.message().trim().length())),conversation);
        return new StartedChat(token,conversation);
    }

    private String token(){byte[] bytes=new byte[32];RANDOM.nextBytes(bytes);return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);}
    private String hash(String token){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));}catch(Exception ex){throw new IllegalStateException(ex);}}
    public record StartChat(@NotBlank @Size(max=120) String name,@NotBlank @Size(max=4000) String message){}
    public record StartedChat(String token,UUID conversationId){}
}
