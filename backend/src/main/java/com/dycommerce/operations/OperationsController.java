package com.dycommerce.operations;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/businesses/{businessId}")
public class OperationsController {
    private final OperationsService operations;
    public OperationsController(OperationsService operations) { this.operations = operations; }

    @GetMapping("/customers")
    public List<OperationsService.Customer> customers(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId) {
        return operations.customers(userId(jwt), businessId);
    }
    @PostMapping("/customers") @ResponseStatus(HttpStatus.CREATED)
    public OperationsService.Customer customer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId, @Valid @RequestBody CustomerRequest request) {
        return operations.createCustomer(userId(jwt), businessId, request);
    }
    @GetMapping("/orders")
    public List<OperationsService.CustomerOrder> orders(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId) {
        return operations.orders(userId(jwt), businessId);
    }
    @PostMapping("/orders") @ResponseStatus(HttpStatus.CREATED)
    public OperationsService.CustomerOrder order(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId, @Valid @RequestBody OrderRequest request) {
        return operations.createOrder(userId(jwt), businessId, request);
    }
    @PutMapping("/orders/{orderId}/status")
    public OperationsService.CustomerOrder orderStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId, @PathVariable UUID orderId, @Valid @RequestBody StatusRequest request) {
        return operations.updateOrderStatus(userId(jwt), businessId, orderId, request.status());
    }
    @GetMapping("/orders/{orderId}/fulfillment-lines")
    public List<OperationsService.OrderFulfillmentLine> orderFulfillmentLines(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable UUID orderId){return operations.orderFulfillmentLines(userId(jwt),businessId,orderId);}
    @PostMapping("/orders/{orderId}/fulfill-via-pos")
    public com.dycommerce.sales.SalesService.Receipt fulfillOrderViaPos(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable UUID orderId,@Valid @RequestBody OrderFulfillmentRequest request){return operations.fulfillOrderViaPos(userId(jwt),businessId,orderId,request);}
    @PostMapping("/orders/{orderId}/payments")
    public OperationsService.CustomerOrder orderPayment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId, @PathVariable UUID orderId, @Valid @RequestBody OrderPaymentRequest request) {
        return operations.recordOrderPayment(userId(jwt), businessId, orderId, request);
    }
    @PostMapping("/orders/{orderId}/returns") @ResponseStatus(HttpStatus.CREATED)
    public OperationsService.OrderReturn returnOrder(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId, @PathVariable UUID orderId, @Valid @RequestBody OrderReturnRequest request) {
        return operations.returnOrder(userId(jwt), businessId, orderId, request.reason());
    }
    @GetMapping("/payments")
    public List<OperationsService.Payment> payments(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId) {
        return operations.payments(userId(jwt), businessId);
    }
    @PostMapping("/purchase-orders") @ResponseStatus(HttpStatus.CREATED)
    public OperationsService.PurchaseOrder purchase(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId, @Valid @RequestBody PurchaseRequest request) {
        return operations.createPurchase(userId(jwt), businessId, request);
    }
    @GetMapping("/purchase-orders")
    public List<OperationsService.PurchaseOrder> purchaseOrders(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId) {
        return operations.purchaseOrders(userId(jwt), businessId);
    }
    @PutMapping("/purchase-orders/{purchaseOrderId}/approve")
    public OperationsService.PurchaseOrder approvePurchase(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId, @PathVariable UUID purchaseOrderId) {
        return operations.approvePurchase(userId(jwt), businessId, purchaseOrderId);
    }
    @PostMapping("/purchase-orders/{purchaseOrderId}/receipts")
    public OperationsService.PurchaseOrder receivePurchase(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId, @PathVariable UUID purchaseOrderId, @Valid @RequestBody PurchaseReceiptRequest request) {
        return operations.receivePurchase(userId(jwt), businessId, purchaseOrderId, request);
    }
    @PostMapping("/purchase-orders/{purchaseOrderId}/payments")
    public OperationsService.PurchaseOrder purchasePayment(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable UUID purchaseOrderId,@Valid @RequestBody PurchasePaymentRequest request){return operations.payPurchase(userId(jwt),businessId,purchaseOrderId,request);}
    @PostMapping("/purchase-orders/{purchaseOrderId}/returns") @ResponseStatus(HttpStatus.CREATED)
    public OperationsService.PurchaseOrder purchaseReturn(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable UUID purchaseOrderId,@Valid @RequestBody PurchaseReturnRequest request){return operations.returnPurchase(userId(jwt),businessId,purchaseOrderId,request);}
    @PostMapping("/purchase-orders/{purchaseOrderId}/credit-applications")
    public OperationsService.PurchaseOrder applySupplierCredit(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable UUID purchaseOrderId,@Valid @RequestBody SupplierCreditApplicationRequest request){return operations.applySupplierCredit(userId(jwt),businessId,purchaseOrderId,request);}
    @PostMapping("/sales/{saleId}/returns") @ResponseStatus(HttpStatus.CREATED)
    public OperationsService.SaleReturn returnSale(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId, @PathVariable UUID saleId, @Valid @RequestBody ReturnRequest request) {
        return operations.returnSale(userId(jwt), businessId, saleId, request);
    }
    @GetMapping("/warranty-claims")
    public List<OperationsService.WarrantyClaim> warrantyClaims(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId) {
        return operations.warrantyClaims(userId(jwt), businessId);
    }
    @PostMapping("/warranty-claims") @ResponseStatus(HttpStatus.CREATED)
    public OperationsService.WarrantyClaim warrantyClaim(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId, @Valid @RequestBody WarrantyClaimRequest request) {
        return operations.createWarrantyClaim(userId(jwt), businessId, request);
    }
    @PutMapping("/warranty-claims/{claimId}")
    public OperationsService.WarrantyClaim warrantyClaimStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId, @PathVariable UUID claimId, @Valid @RequestBody WarrantyClaimUpdate request) {
        return operations.updateWarrantyClaim(userId(jwt), businessId, claimId, request);
    }
    private UUID userId(Jwt jwt) { return UUID.fromString(jwt.getSubject()); }

    public record CustomerRequest(@NotBlank @Size(max=160) String name, @Size(max=254) String email, @Size(max=40) String phone) {}
    public record OrderRequest(@NotNull UUID branchId, @NotNull UUID customerId, @NotNull @Valid @Size(min=1,max=100) List<OrderLine> lines, @jakarta.validation.constraints.DecimalMin("0") @jakarta.validation.constraints.DecimalMax("100") BigDecimal discountPercent, @jakarta.validation.constraints.DecimalMin("0") BigDecimal shippingFee) {}
    public record OrderLine(@NotNull UUID variantId, @NotNull @DecimalMin("0.001") BigDecimal quantity) {}
    public record StatusRequest(@NotBlank String status) {}
    public record OrderReturnRequest(@NotBlank @Size(max=300) String reason) {}
    public record OrderPaymentRequest(@NotNull @DecimalMin("0.01") BigDecimal amount, @NotBlank String method) {}
    public record OrderFulfillmentRequest(@NotNull @Valid @Size(max=100) List<OrderFulfillmentSerials> lines){}
    public record OrderFulfillmentSerials(@NotNull UUID variantId,List<@NotBlank @Size(max=120) String> serialNumbers){}
    public record PurchaseRequest(@NotNull UUID branchId, @NotNull UUID supplierId, @NotNull @Valid @Size(min=1,max=100) List<PurchaseLine> lines) {}
    public record PurchaseLine(@NotNull UUID variantId, @NotNull @DecimalMin("0.001") BigDecimal quantity, @NotNull @DecimalMin("0.00") BigDecimal unitCost) {}
    public record PurchaseReceiptRequest(@NotNull @Valid @Size(min=1,max=100) List<PurchaseReceiptLine> lines) {}
    public record PurchaseReceiptLine(@NotNull UUID purchaseOrderItemId, @NotNull @DecimalMin("0.001") BigDecimal quantity, @Size(max=100) String batchNumber, java.time.LocalDate expiryDate, List<String> serialNumbers) {}
    public record PurchasePaymentRequest(@NotNull @DecimalMin("0.01") BigDecimal amount,@NotBlank String method,@Size(max=120) String paymentReference){}
    public record PurchaseReturnRequest(@NotBlank @Size(max=300) String reason,@Size(max=120) String creditReference,@NotNull @Valid @Size(min=1,max=100) List<PurchaseReturnLine> lines){}
    public record PurchaseReturnLine(@NotNull UUID purchaseOrderItemId,@NotNull @DecimalMin("0.001") BigDecimal quantity,@Size(max=100) String batchNumber,@Size(max=100) List<@NotBlank @Size(max=120) String> serialNumbers){}
    public record SupplierCreditApplicationRequest(@NotNull UUID sourcePurchaseOrderId,@NotNull @DecimalMin("0.01") BigDecimal amount){}
    public record ReturnRequest(@NotBlank @Size(max=300) String reason, @NotNull @Valid @Size(min=1,max=100) List<ReturnLine> lines) {}
    public record ReturnLine(@NotNull UUID saleItemId, @NotNull @DecimalMin("0.001") BigDecimal quantity,
                             List<String> serialNumbers, @Valid List<BatchReturn> batches) {}
    public record BatchReturn(@NotBlank @Size(max=100) String batchNumber, @NotNull @DecimalMin("0.001") BigDecimal quantity) {}
    public record WarrantyClaimRequest(@NotBlank @Size(max=120) String serialNumber, @NotBlank @Size(max=500) String issue) {}
    public record WarrantyClaimUpdate(@NotBlank String status, @Size(max=500) String resolution, @Size(max=120) String replacementSerialNumber) {}
}
