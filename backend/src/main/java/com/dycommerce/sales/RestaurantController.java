package com.dycommerce.sales;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.DeleteMapping;

@RestController
@RequestMapping("/api/businesses/{businessId}/restaurant")
public class RestaurantController {
    private final RestaurantService restaurant;
    private final RestaurantTabService tabs;
    public RestaurantController(RestaurantService restaurant,RestaurantTabService tabs) { this.restaurant = restaurant; this.tabs=tabs; }

    @GetMapping("/tables")
    public List<RestaurantService.RestaurantTable> tables(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                                           @RequestParam UUID branchId) {
        return restaurant.tables(userId(jwt), businessId, branchId);
    }

    @PostMapping("/tables")
    public RestaurantService.RestaurantTable addTable(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                                       @Valid @RequestBody TableRequest request) {
        return restaurant.addTable(userId(jwt), businessId, request.branchId(), request.name(), request.seats());
    }

    @GetMapping("/kitchen")
    public List<RestaurantService.KitchenTicket> kitchen(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                                         @RequestParam UUID branchId) {
        return restaurant.kitchen(userId(jwt), businessId, branchId);
    }

    @PutMapping("/kitchen/{ticketId}")
    public RestaurantService.KitchenTicket updateKitchen(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                                         @PathVariable UUID ticketId, @Valid @RequestBody KitchenStatusRequest request) {
        return restaurant.updateKitchen(userId(jwt), businessId, request.branchId(), ticketId, request.status());
    }

    @GetMapping("/tabs")
    public List<RestaurantTabService.Tab> openTabs(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@RequestParam UUID branchId){return tabs.list(userId(jwt),businessId,branchId);}

    @PostMapping("/tabs")
    public RestaurantTabService.Tab addTabItems(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@Valid @RequestBody TabItemsRequest request){return tabs.addItemsAndSend(userId(jwt),businessId,request.branchId(),request.tableId(),request.lines().stream().map(i->new RestaurantTabService.NewItem(i.variantId(),i.quantity(),i.kitchenNote())).toList());}

    @PostMapping("/tabs/{tabId}/send-to-kitchen")
    public List<RestaurantTabService.KitchenTicket> sendToKitchen(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable UUID tabId,@RequestParam UUID branchId){return tabs.send(userId(jwt),businessId,branchId,tabId);}

    @DeleteMapping("/tabs/{tabId}")
    public void cancelTab(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable UUID tabId,@RequestParam UUID branchId){tabs.cancel(userId(jwt),businessId,branchId,tabId);}

    @GetMapping("/tab-kitchen")
    public List<RestaurantTabService.KitchenTicket> openTabKitchen(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@RequestParam UUID branchId){return tabs.kitchen(userId(jwt),businessId,branchId);}

    @PutMapping("/tab-kitchen/{ticketId}")
    public RestaurantTabService.KitchenTicket updateTabKitchen(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable UUID ticketId,@Valid @RequestBody KitchenStatusRequest request){return tabs.updateKitchen(userId(jwt),businessId,request.branchId(),ticketId,request.status());}

    private UUID userId(Jwt jwt) { return UUID.fromString(jwt.getSubject()); }
    public record TableRequest(@NotNull UUID branchId, @NotBlank @Size(max = 60) String name, @Min(1) int seats) {}
    public record KitchenStatusRequest(@NotNull UUID branchId, @NotBlank String status) {}
    public record TabItemsRequest(@NotNull UUID branchId,@NotNull UUID tableId,@NotEmpty List<@Valid @NotNull TabItemRequest> lines){}
    public record TabItemRequest(@NotNull UUID variantId,@NotNull @DecimalMin("0.001") @Digits(integer=12,fraction=3) java.math.BigDecimal quantity,@Size(max=300) String kitchenNote){}
}
