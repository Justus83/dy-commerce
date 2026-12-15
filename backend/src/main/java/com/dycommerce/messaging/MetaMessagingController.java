package com.dycommerce.messaging;

import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class MetaMessagingController {
    private final JdbcTemplate jdbc;private final MetaMessagingService messaging;
    public MetaMessagingController(JdbcTemplate jdbc,MetaMessagingService messaging){this.jdbc=jdbc;this.messaging=messaging;}
    @GetMapping("/api/businesses/{businessId}/messaging-channels") public java.util.List<MetaMessagingService.ChannelView> channels(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId){ownerOrManager(jwt,businessId);return messaging.channels(businessId);}
    @PutMapping("/api/businesses/{businessId}/messaging-channels") public java.util.List<MetaMessagingService.ChannelView> configure(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@Valid @RequestBody ChannelRequest input){owner(jwt,businessId);messaging.configure(businessId,UUID.fromString(jwt.getSubject()),new MetaMessagingService.ChannelInput(input.channel(),input.externalAccountId(),input.accessToken(),input.appSecret(),input.verifyToken()));return messaging.channels(businessId);}
    @DeleteMapping("/api/businesses/{businessId}/messaging-channels/{channel}") public java.util.List<MetaMessagingService.ChannelView> disconnect(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable String channel){owner(jwt,businessId);messaging.disconnect(businessId,channel);return messaging.channels(businessId);}
    @GetMapping("/api/messaging/meta/webhook") public String verify(@RequestParam(name="hub.mode",required=false) String mode,@RequestParam(name="hub.verify_token",required=false) String token,@RequestParam(name="hub.challenge",required=false) String challenge){return messaging.verify(mode,token,challenge);}
    @PostMapping("/api/messaging/meta/webhook") @ResponseStatus(HttpStatus.OK) public void webhook(@RequestBody byte[] body,@RequestHeader(value="X-Hub-Signature-256",required=false) String signature){messaging.webhook(body,signature);}
    private void ownerOrManager(Jwt jwt,UUID business){role(jwt,business);}
    private void owner(Jwt jwt,UUID business){if(!"OWNER".equals(role(jwt,business)))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only the business owner can configure messaging integrations");}
    private String role(Jwt jwt,UUID business){return jdbc.query("SELECT role FROM business_memberships WHERE business_id=? AND user_id=?",(rs,n)->rs.getString(1),business.toString(),jwt.getSubject()).stream().findFirst().filter(r->java.util.List.of("OWNER","ADMINISTRATOR","MANAGER").contains(r)).orElseThrow(()->new ResponseStatusException(HttpStatus.FORBIDDEN,"Owner, administrator or manager access required"));}
    public record ChannelRequest(@NotBlank @Size(max=20) String channel,@NotBlank @Size(max=190) String externalAccountId,@NotBlank @Size(max=500) String accessToken,@NotBlank @Size(max=500) String appSecret,@NotBlank @Size(max=200) String verifyToken){}
}
