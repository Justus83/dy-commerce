package com.dycommerce.inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
@RequestMapping("/api/businesses/{businessId}/inventory")
public class InventoryController {
    private final InventoryService inventory;

    public InventoryController(InventoryService inventory) { this.inventory = inventory; }

    @GetMapping
    public InventoryService.Overview overview(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId) {
        return inventory.overview(userId(jwt), businessId);
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryService.NamedItem category(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                                @Valid @RequestBody NameRequest request) {
        return inventory.createCategory(userId(jwt), businessId, request.name());
    }

    @PostMapping("/brands")
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryService.NamedItem brand(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                             @Valid @RequestBody NameRequest request) {
        return inventory.createBrand(userId(jwt), businessId, request.name());
    }

    @PostMapping("/suppliers")
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryService.SupplierSummary supplier(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                                       @Valid @RequestBody SupplierRequest request) {
        return inventory.createSupplier(userId(jwt), businessId, new InventoryService.SupplierInput(request.name(), request.email(), request.phone()));
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryService.ProductSummary product(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                                     @Valid @RequestBody ProductRequest request) {
        return inventory.createProduct(userId(jwt), businessId, new InventoryService.ProductInput(request.categoryId(), request.brandId(),
                request.name(), request.description(), request.variantName(), request.sku(), request.barcode(), request.costPrice(),
                request.sellingPrice(), request.lowStockLevel(), request.color(), request.size(), request.unitOfMeasure(), request.batchTracked(),
                request.serialTracked(), request.warrantyMonths(), request.scaleBarcodePrefix(), request.scalePlu(),request.imageUrl(),request.scaleBarcodeMode()));
    }

    @PostMapping("/products/{productId}/variants")
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryService.VariantSummary variant(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                                     @PathVariable UUID productId, @Valid @RequestBody VariantRequest request) {
        return inventory.addVariant(userId(jwt), businessId, productId, new InventoryService.VariantInput(request.name(), request.sku(),
                request.barcode(), request.costPrice(), request.sellingPrice(), request.lowStockLevel(), request.color(), request.size(),
                request.unitOfMeasure(), request.batchTracked(), request.serialTracked(), request.warrantyMonths(), request.scaleBarcodePrefix(), request.scalePlu(),request.scaleBarcodeMode()));
    }

    @PostMapping("/stock-movements")
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryService.MovementSummary stock(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                                   @Valid @RequestBody StockRequest request) {
        return inventory.moveStock(userId(jwt), businessId, new InventoryService.StockInput(request.branchId(), request.variantId(),
                request.movementType(), request.quantity(), request.reason(), request.supplierId(), request.batchNumber(), request.expiryDate(), request.serialNumbers()));
    }

    private UUID userId(Jwt jwt) { return UUID.fromString(jwt.getSubject()); }

    public record NameRequest(@NotBlank @Size(max = 100) String name) {}
    public record SupplierRequest(@NotBlank @Size(max = 150) String name,
                                  @Size(max = 254) @Email String email,
                                  @Size(max = 40) String phone) {}
    public record ProductRequest(UUID categoryId, UUID brandId,
                                 @NotBlank @Size(max = 180) String name,
                                 @Size(max = 500) String description,
                                 @Size(max = 120) String variantName,
                                 @NotBlank @Size(max = 80) String sku,
                                 @Size(max = 120) String barcode,
                                 @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal costPrice,
                                 @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal sellingPrice,
                                 @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 3) BigDecimal lowStockLevel,
                                 @Size(max = 60) String color, @Size(max = 60) String size, @Size(max = 24) String unitOfMeasure,
                                 boolean batchTracked, boolean serialTracked, int warrantyMonths, @Size(max=2) String scaleBarcodePrefix, @Size(max=5) String scalePlu,
                                 @Size(max=1000) @jakarta.validation.constraints.Pattern(regexp="^(|https?://[^\\s]+|/api/public-media/[0-9a-fA-F-]{36}/[0-9a-fA-F-]{36})$") String imageUrl,
                                 @Size(max=12) String scaleBarcodeMode) {}
    public record VariantRequest(@NotBlank @Size(max = 120) String name,
                                 @NotBlank @Size(max = 80) String sku,
                                 @Size(max = 120) String barcode,
                                 @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal costPrice,
                                 @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal sellingPrice,
                                 @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 3) BigDecimal lowStockLevel,
                                 @Size(max = 60) String color, @Size(max = 60) String size, @Size(max = 24) String unitOfMeasure,
                                 boolean batchTracked, boolean serialTracked, int warrantyMonths, @Size(max=2) String scaleBarcodePrefix, @Size(max=5) String scalePlu,@Size(max=12) String scaleBarcodeMode) {}
    public record StockRequest(@NotNull UUID branchId,
                               @NotNull UUID variantId,
                               @NotBlank String movementType,
                               @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 3) BigDecimal quantity,
                               @NotBlank @Size(max = 300) String reason,
                               UUID supplierId,
                               @Size(max = 100) String batchNumber,
                               LocalDate expiryDate,
                               List<@NotBlank @Size(max = 120) String> serialNumbers) {}
}
