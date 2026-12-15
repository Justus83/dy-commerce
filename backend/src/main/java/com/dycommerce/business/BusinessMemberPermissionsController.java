package com.dycommerce.business;

import com.dycommerce.audit.BusinessActivityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/businesses/{businessId}/members/{memberId}/permissions")
public class BusinessMemberPermissionsController {
    private final JdbcTemplate jdbc;
    private final BusinessPermissionService permissions;
    private final BusinessActivityService activity;

    public BusinessMemberPermissionsController(JdbcTemplate jdbc, BusinessPermissionService permissions, BusinessActivityService activity) {
        this.jdbc = jdbc; this.permissions = permissions; this.activity = activity;
    }

    @GetMapping
    public List<BusinessPermissionService.PermissionView> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId, @PathVariable UUID memberId) {
        UUID actor = requireOwner(jwt, businessId);
        if (actor.equals(memberId)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The owner permissions are managed by the owner role");
        return permissions.forMember(businessId, memberId);
    }

    @PutMapping @Transactional
    public List<BusinessPermissionService.PermissionView> save(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                                                @PathVariable UUID memberId, @Valid @RequestBody PermissionUpdate input) {
        UUID actor = requireOwner(jwt, businessId);
        if (actor.equals(memberId)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The owner permissions are managed by the owner role");
        if (input.permissions().size() != BusinessPermissionService.PERMISSIONS.size() || !input.permissions().keySet().equals(java.util.Set.copyOf(BusinessPermissionService.PERMISSIONS)) || input.permissions().containsValue(null))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an allow or deny setting for every listed permission");
        jdbc.update("DELETE FROM business_member_permission_overrides WHERE business_id=? AND user_id=?", businessId.toString(), memberId.toString());
        for (String code : BusinessPermissionService.PERMISSIONS) jdbc.update("INSERT INTO business_member_permission_overrides(business_id,user_id,permission_code,allowed,updated_by) VALUES(?,?,?,?,?)", businessId.toString(), memberId.toString(), code, input.permissions().get(code), actor.toString());
        activity.record(businessId, actor, "MEMBER_PERMISSIONS_UPDATED", "BUSINESS_MEMBER", memberId, "Updated staff permissions");
        return permissions.forMember(businessId, memberId);
    }

    private UUID requireOwner(Jwt jwt, UUID businessId) {
        UUID actor = UUID.fromString(jwt.getSubject());
        String role = jdbc.query("SELECT role FROM business_memberships WHERE business_id=? AND user_id=?", (rs, n) -> rs.getString(1), businessId.toString(), actor.toString()).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Business not found"));
        if (!"OWNER".equals(role)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the business owner can change member permissions");
        if (jdbc.queryForObject("SELECT COUNT(*) FROM business_memberships WHERE business_id=? AND user_id=?", Integer.class, businessId.toString(), actor.toString()) == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Business not found");
        return actor;
    }

    public record PermissionUpdate(@NotNull Map<String, Boolean> permissions) { }
}
