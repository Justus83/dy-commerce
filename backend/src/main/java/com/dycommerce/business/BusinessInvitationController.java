package com.dycommerce.business;

import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/business-invitations")
public class BusinessInvitationController {
    private final BusinessService businesses;
    public BusinessInvitationController(BusinessService businesses){this.businesses=businesses;}
    @PostMapping("/{token}/accept") public BusinessService.BusinessSummary accept(@AuthenticationPrincipal Jwt jwt,@PathVariable String token){return businesses.acceptInvitation(UUID.fromString(jwt.getSubject()),token);}
}
