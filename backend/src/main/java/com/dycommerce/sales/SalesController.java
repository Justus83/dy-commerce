package com.dycommerce.sales;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/businesses/{businessId}/sales")
public class SalesController {
    private final SalesService sales;

    public SalesController(SalesService sales) { this.sales = sales; }

    @GetMapping
    public List<SalesService.SaleSummary> recent(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId) {
        return sales.recentSales(UUID.fromString(jwt.getSubject()), businessId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SalesService.Receipt checkout(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                          @Valid @RequestBody CheckoutRequest request) {
        return sales.completeSale(UUID.fromString(jwt.getSubject()), businessId,
                new SalesService.SaleRequest(request.branchId(), request.tableId(), request.tabId(), request.customerOrderId(), request.discountPercent(), request.paymentMethod(),request.paymentReference(),request.amountTendered(),
                        request.lines().stream().map(line -> new SalesService.SaleLineRequest(line.variantId(), line.quantity(), line.serialNumbers())).toList()));
    }

    @GetMapping("/{saleId}")
    public SalesService.Receipt receipt(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                        @PathVariable UUID saleId) {
        return sales.getReceipt(UUID.fromString(jwt.getSubject()), businessId, saleId);
    }

    public record CheckoutRequest(@NotNull UUID branchId,
                                  UUID tableId,
                                  UUID tabId,
                                  UUID customerOrderId,
                                  @NotNull @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2) BigDecimal discountPercent,
                                  @Pattern(regexp="^(|CASH|CARD|DIGITAL)$") String paymentMethod,
                                  @Size(max=120) String paymentReference,
                                  @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal amountTendered,
                                  @NotEmpty List<@Valid @NotNull CheckoutLine> lines) {}
    public record CheckoutLine(@NotNull UUID variantId,
                               @NotNull @DecimalMin(value = "0.001") @Digits(integer = 12, fraction = 3) BigDecimal quantity,
                               List<String> serialNumbers) {}
}
