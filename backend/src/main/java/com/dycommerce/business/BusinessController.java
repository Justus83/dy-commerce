package com.dycommerce.business;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/businesses")
public class BusinessController {
    private final BusinessService businessService;

    public BusinessController(BusinessService businessService) {
        this.businessService = businessService;
    }

    @GetMapping
    public List<BusinessService.BusinessSummary> list(@AuthenticationPrincipal Jwt jwt) {
        return businessService.listForUser(userId(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BusinessService.BusinessSummary create(@AuthenticationPrincipal Jwt jwt,
                                                    @Valid @RequestBody CreateBusinessRequest request) {
        return businessService.create(userId(jwt), request.name(), request.businessType());
    }

    @GetMapping("/{businessId}")
    public BusinessService.BusinessSummary get(@AuthenticationPrincipal Jwt jwt,
                                                @PathVariable UUID businessId) {
        return businessService.getForUser(userId(jwt), businessId);
    }

    @PutMapping("/{businessId}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId){businessService.archive(userId(jwt),businessId);}

    @GetMapping("/{businessId}/settings")
    public BusinessService.BusinessSettings settings(@AuthenticationPrincipal Jwt jwt,
                                                       @PathVariable UUID businessId) {
        return businessService.getSettings(userId(jwt), businessId);
    }

    @PutMapping("/{businessId}/settings")
    public BusinessService.BusinessSettings updateSettings(@AuthenticationPrincipal Jwt jwt,
                                                            @PathVariable UUID businessId,
                                                            @Valid @RequestBody SettingsRequest request) {
        return businessService.saveSettings(userId(jwt), businessId, new BusinessService.SettingsUpdate(
                request.name(), request.businessType(), request.logoUrl(), request.address(), request.contactPhone(),
                request.contactEmail(), request.website(), request.currency(), request.timeZone(), request.taxName(),
                request.taxRate(), request.receiptFooter(), request.receiptShowLogo(), request.acceptCash(),
                request.acceptCard(), request.acceptDigital()));
    }

    @GetMapping("/{businessId}/branches")
    public List<BusinessService.BranchSummary> branches(@AuthenticationPrincipal Jwt jwt,
                                                         @PathVariable UUID businessId) {
        return businessService.listBranches(userId(jwt), businessId);
    }

    @PostMapping("/{businessId}/branches")
    @ResponseStatus(HttpStatus.CREATED)
    public BusinessService.BranchSummary createBranch(@AuthenticationPrincipal Jwt jwt,
                                                       @PathVariable UUID businessId,
                                                       @Valid @RequestBody CreateBranchRequest request) {
        return businessService.createBranch(userId(jwt), businessId, request.name());
    }

    @GetMapping("/{businessId}/members")
    public List<BusinessService.MemberSummary> members(@AuthenticationPrincipal Jwt jwt,
                                                       @PathVariable UUID businessId) {
        return businessService.listMembers(userId(jwt), businessId);
    }

    @PostMapping("/{businessId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public BusinessService.MemberSummary addMember(@AuthenticationPrincipal Jwt jwt,
                                                    @PathVariable UUID businessId,
                                                    @Valid @RequestBody AddMemberRequest request) {
        return businessService.addMember(userId(jwt), businessId, request.email(), request.role(), request.branchIds());
    }

    @PostMapping("/{businessId}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public BusinessService.InvitationCreated inviteMember(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@Valid @RequestBody AddMemberRequest request){return businessService.inviteMember(userId(jwt),businessId,request.email(),request.role(),request.branchIds());}

    @org.springframework.web.bind.annotation.DeleteMapping("/{businessId}/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable UUID memberId){businessService.removeMember(userId(jwt),businessId,memberId);}

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    public record CreateBusinessRequest(@NotBlank @Size(max = 150) String name,
                                        @NotBlank String businessType) {}
    public record CreateBranchRequest(@NotBlank @Size(max = 120) String name) {}
    public record AddMemberRequest(@NotBlank @jakarta.validation.constraints.Email String email,
                                   @NotBlank String role,
                                   @NotEmpty List<@NotNull UUID> branchIds) {}
    public record SettingsRequest(@NotBlank @Size(max = 150) String name,
                                  @NotBlank String businessType,
                                  @Size(max = 500) String logoUrl,
                                  @Size(max = 300) String address,
                                  @Size(max = 40) String contactPhone,
                                  @Size(max = 254) String contactEmail,
                                  @Size(max = 255) String website,
                                  @NotBlank @Size(min = 3, max = 3) String currency,
                                  @NotBlank @Size(max = 64) String timeZone,
                                  @NotBlank @Size(max = 80) String taxName,
                                  @NotNull @DecimalMin("0.00") @DecimalMax("100.00") java.math.BigDecimal taxRate,
                                  @Size(max = 250) String receiptFooter,
                                  boolean receiptShowLogo,
                                  boolean acceptCash,
                                  boolean acceptCard,
                                  boolean acceptDigital) {}
}
