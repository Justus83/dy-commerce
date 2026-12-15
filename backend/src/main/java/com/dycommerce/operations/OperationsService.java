package com.dycommerce.operations;

import com.dycommerce.inventory.InventoryService;
import com.dycommerce.business.BusinessPermissionService;
import com.dycommerce.audit.BusinessActivityService;
import com.dycommerce.sales.SalesService;
import com.dycommerce.notifications.BusinessNotificationService;
import com.dycommerce.notifications.CustomerOrderNotificationService;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OperationsService {
    private final JdbcTemplate jdbc;
    private final InventoryService inventory;
    private final SalesService sales;
    private final BusinessNotificationService notifications;
    private final CustomerOrderNotificationService customerNotifications;
    private final BusinessPermissionService permissions;
    private final BusinessActivityService activity;
    public OperationsService(JdbcTemplate jdbc, InventoryService inventory,SalesService sales,BusinessNotificationService notifications,CustomerOrderNotificationService customerNotifications,BusinessPermissionService permissions,BusinessActivityService activity) { this.jdbc = jdbc; this.inventory = inventory;this.sales=sales;this.notifications=notifications;this.customerNotifications=customerNotifications;this.permissions=permissions;this.activity=activity; }

    public List<Customer> customers(UUID userId, UUID businessId) {
        requireMember(userId, businessId);
        return jdbc.query("SELECT id,name,email,phone,created_at FROM customers WHERE business_id=? ORDER BY name",
                (rs,n) -> new Customer(UUID.fromString(rs.getString(1)),rs.getString(2),rs.getString(3),rs.getString(4),rs.getTimestamp(5).toInstant()), businessId.toString());
    }
    @Transactional
    public Customer createCustomer(UUID userId, UUID businessId, OperationsController.CustomerRequest input) {
        requireMember(userId,businessId);
        UUID id=UUID.randomUUID(); Instant now=Instant.now();
        jdbc.update("INSERT INTO customers (id,business_id,name,email,phone,created_at) VALUES (?,?,?,?,?,?)",id.toString(),businessId.toString(),input.name().trim(),blankToNull(input.email()),blankToNull(input.phone()),Timestamp.from(now));
        return new Customer(id,input.name().trim(),blankToNull(input.email()),blankToNull(input.phone()),now);
    }
    public List<CustomerOrder> orders(UUID userId, UUID businessId) {
        requireMember(userId,businessId);
        String role=roleFor(userId,businessId);
        return jdbc.query("SELECT o.id,o.branch_id,o.customer_id,o.order_number,o.status,o.total,o.paid_total,o.created_at,(SELECT s.id FROM sales s WHERE s.customer_order_id=o.id),o.delivery_method,o.delivery_address fulfilled_sale_id FROM customer_orders o WHERE o.business_id=? AND (?='OWNER' OR EXISTS (SELECT 1 FROM business_membership_branches mb WHERE mb.business_id=o.business_id AND mb.branch_id=o.branch_id AND mb.user_id=?)) ORDER BY o.created_at DESC LIMIT 100",
                (rs,n) -> new CustomerOrder(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getString(4),rs.getString(5),rs.getBigDecimal(6),rs.getBigDecimal(7),rs.getTimestamp(8).toInstant(),rs.getString(9)==null?null:UUID.fromString(rs.getString(9)),rs.getString(10),rs.getString(11)),businessId.toString(),role,userId.toString());
    }
    public List<OrderFulfillmentLine> orderFulfillmentLines(UUID userId,UUID businessId,UUID orderId){
        CustomerOrder order=jdbc.query("SELECT id,branch_id,customer_id,order_number,status,total,paid_total,created_at,(SELECT s.id FROM sales s WHERE s.customer_order_id=o.id),o.delivery_method,o.delivery_address FROM customer_orders o WHERE id=? AND business_id=?",(rs,n)->new CustomerOrder(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getString(4),rs.getString(5),rs.getBigDecimal(6),rs.getBigDecimal(7),rs.getTimestamp(8).toInstant(),rs.getString(9)==null?null:UUID.fromString(rs.getString(9)),rs.getString(10),rs.getString(11)),orderId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Order not found"));
        requireBranch(userId,businessId,order.branchId());if(!"PROCESSING".equals(order.status()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Start processing this order before fulfillment");
        return jdbc.query("SELECT oi.variant_id,p.name,v.name,v.sku,oi.quantity,v.serial_tracked,v.batch_tracked FROM customer_order_items oi JOIN inventory_variants v ON v.id=oi.variant_id AND v.business_id=oi.business_id JOIN inventory_products p ON p.id=v.product_id AND p.business_id=v.business_id WHERE oi.order_id=? AND oi.business_id=? ORDER BY p.name,v.name",(rs,n)->new OrderFulfillmentLine(UUID.fromString(rs.getString(1)),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBigDecimal(5),rs.getBoolean(6),rs.getBoolean(7)),orderId.toString(),businessId.toString());
    }
    @Transactional
    public SalesService.Receipt fulfillOrderViaPos(UUID userId,UUID businessId,UUID orderId,OperationsController.OrderFulfillmentRequest request){
        permissions.require(userId,businessId,"MANAGE_ORDERS");
        CustomerOrder order=jdbc.query("SELECT o.id,o.branch_id,o.customer_id,o.order_number,o.status,o.total,o.paid_total,o.created_at,(SELECT s.id FROM sales s WHERE s.customer_order_id=o.id),o.delivery_method,o.delivery_address FROM customer_orders o WHERE o.id=? AND o.business_id=? FOR UPDATE",(rs,n)->new CustomerOrder(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getString(4),rs.getString(5),rs.getBigDecimal(6),rs.getBigDecimal(7),rs.getTimestamp(8).toInstant(),rs.getString(9)==null?null:UUID.fromString(rs.getString(9)),rs.getString(10),rs.getString(11)),orderId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Order not found"));
        requireBranch(userId,businessId,order.branchId());if(order.fulfilledSaleId()!=null)throw new ResponseStatusException(HttpStatus.CONFLICT,"This order already has a POS receipt");
        List<SalesService.SaleLineRequest> serialEntries=request.lines().stream().map(line->new SalesService.SaleLineRequest(line.variantId(),BigDecimal.ONE,line.serialNumbers()==null?List.of():line.serialNumbers())).toList();
        return sales.completeSale(userId,businessId,new SalesService.SaleRequest(order.branchId(),null,null,orderId,BigDecimal.ZERO,BigDecimal.ZERO,serialEntries));
    }
    @Transactional
    public CustomerOrder createOrder(UUID userId, UUID businessId, OperationsController.OrderRequest input) {
        permissions.require(userId,businessId,"MANAGE_ORDERS");
        requireBranch(userId,businessId,input.branchId()); requireCustomer(businessId,input.customerId());
        String role=roleFor(userId,businessId);
        BigDecimal discountRate=input.discountPercent()==null?BigDecimal.ZERO:input.discountPercent();
        BigDecimal shipping=input.shippingFee()==null?BigDecimal.ZERO:input.shippingFee().setScale(2,java.math.RoundingMode.HALF_UP);
        if(discountRate.signum()>0) permissions.require(userId,businessId,"APPLY_DISCOUNTS");
        BigDecimal taxRate=jdbc.queryForObject("SELECT tax_rate FROM businesses WHERE id=?",BigDecimal.class,businessId.toString());
        UUID id=UUID.randomUUID(); String number="ORD-"+id.toString().substring(0,8).toUpperCase(); Instant now=Instant.now();
        BigDecimal subtotal=BigDecimal.ZERO;
        List<OrderItem> items=new java.util.ArrayList<>();
        java.util.Set<UUID> seenVariants=new java.util.HashSet<>();
        for(OperationsController.OrderLine line:input.lines()) {
            if(!seenVariants.add(line.variantId()))throw badRequest("Add each product variant to an order only once");
            OrderItem item=jdbc.query("SELECT selling_price,batch_tracked,serial_tracked FROM inventory_variants WHERE id=? AND business_id=?",(rs,n)->new OrderItem(line.variantId(),line.quantity(),rs.getBigDecimal(1),rs.getBoolean(2),rs.getBoolean(3)),line.variantId().toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Order product not found"));
            items.add(item); subtotal=subtotal.add(item.price().multiply(item.quantity()).setScale(2,java.math.RoundingMode.HALF_UP));
        }
        java.math.RoundingMode rounding=java.math.RoundingMode.HALF_UP;
        subtotal=subtotal.setScale(2,rounding);
        BigDecimal discount=subtotal.multiply(discountRate).divide(new BigDecimal("100"),2,rounding);
        BigDecimal taxable=subtotal.subtract(discount);
        BigDecimal tax=taxable.multiply(taxRate).divide(new BigDecimal("100"),2,rounding);
        BigDecimal shippingFee=input.shippingFee()==null?BigDecimal.ZERO:input.shippingFee().setScale(2,rounding);
        BigDecimal merchandiseTotal=taxable.add(tax).setScale(2,rounding);
        BigDecimal total=merchandiseTotal.add(shippingFee).setScale(2,rounding);
        jdbc.update("INSERT INTO customer_orders (id,business_id,branch_id,customer_id,order_number,status,total,subtotal,discount_percent,discount_amount,tax_rate,tax_amount,shipping_fee,created_by,created_at) VALUES (?,?,?,?,?,'OPEN',?,?,?,?,?,?,?,?,?)",
                id.toString(),businessId.toString(),input.branchId().toString(),input.customerId().toString(),number,total,subtotal,discountRate,discount,taxRate,tax,shippingFee,userId.toString(),Timestamp.from(now));
        BigDecimal allocatedDiscount=BigDecimal.ZERO,allocatedTax=BigDecimal.ZERO;
        for(int index=0;index<items.size();index++) {
            OrderItem item=items.get(index);
            BigDecimal lineGross=item.price().multiply(item.quantity()).setScale(2,rounding);
            BigDecimal lineDiscount=index==items.size()-1?discount.subtract(allocatedDiscount):lineGross.multiply(discountRate).divide(new BigDecimal("100"),2,rounding);
            BigDecimal lineTax=index==items.size()-1?tax.subtract(allocatedTax):lineGross.subtract(lineDiscount).multiply(taxRate).divide(new BigDecimal("100"),2,rounding);
            BigDecimal lineTotal=lineGross.subtract(lineDiscount).add(lineTax).setScale(2,rounding);
            allocatedDiscount=allocatedDiscount.add(lineDiscount);allocatedTax=allocatedTax.add(lineTax);
            jdbc.update("INSERT INTO customer_order_items (id,order_id,business_id,variant_id,quantity,unit_price,discount_amount,tax_amount,line_total) VALUES (?,?,?,?,?,?,?,?,?)",UUID.randomUUID().toString(),id.toString(),businessId.toString(),item.variantId().toString(),item.quantity(),item.price(),lineDiscount,lineTax,lineTotal);
        }
        activity.record(businessId,userId,"ORDER_CREATED","ORDER",id,"Created order "+number+" for "+total.toPlainString());
        return new CustomerOrder(id,input.branchId(),input.customerId(),number,"OPEN",total,BigDecimal.ZERO,now,null);
    }
    @Transactional
    public CustomerOrder updateOrderStatus(UUID userId, UUID businessId, UUID orderId, String rawStatus) {
        permissions.require(userId,businessId,"MANAGE_ORDERS");
        requireMember(userId,businessId); String next=rawStatus.trim().toUpperCase();
        CustomerOrder current=jdbc.query("SELECT o.id,o.branch_id,o.customer_id,o.order_number,o.status,o.total,o.paid_total,o.created_at,(SELECT s.id FROM sales s WHERE s.customer_order_id=o.id),o.delivery_method,o.delivery_address FROM customer_orders o WHERE o.id=? AND o.business_id=? FOR UPDATE",
                (rs,n)->new CustomerOrder(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getString(4),rs.getString(5),rs.getBigDecimal(6),rs.getBigDecimal(7),rs.getTimestamp(8).toInstant(),rs.getString(9)==null?null:UUID.fromString(rs.getString(9)),rs.getString(10),rs.getString(11)),orderId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Order not found"));
        requireBranch(userId,businessId,current.branchId());
        if("CANCELLED".equals(next)&&jdbc.queryForObject("SELECT COUNT(*) FROM payment_transactions WHERE business_id=? AND order_id=? AND status='PENDING'",Integer.class,businessId.toString(),orderId.toString())>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Reconcile the pending M-Pesa payment before cancelling this order");
        if(jdbc.queryForObject("SELECT COUNT(*) FROM mpesa_reversals r JOIN payment_transactions p ON p.id=r.payment_transaction_id WHERE r.business_id=? AND p.order_id=? AND r.status IN ('PENDING','SUBMISSION_UNKNOWN')",Integer.class,businessId.toString(),orderId.toString())>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Wait for the pending M-Pesa reversal result before changing this order");
        boolean allowed=switch(current.status()) { case "OPEN" -> next.equals("CONFIRMED")||next.equals("CANCELLED"); case "CONFIRMED" -> next.equals("PROCESSING")||next.equals("CANCELLED"); case "PROCESSING" -> next.equals("COMPLETED")||next.equals("CANCELLED"); default -> false; };
        if(!allowed) throw new ResponseStatusException(HttpStatus.CONFLICT,"This order cannot move from "+current.status()+" to "+next);
        if("COMPLETED".equals(next)&&current.paidTotal().compareTo(current.total())<0) throw new ResponseStatusException(HttpStatus.CONFLICT,"Record full payment before completing this order");
        boolean reservedOnlineOrder=jdbc.queryForObject("SELECT storefront_token IS NOT NULL FROM customer_orders WHERE id=? AND business_id=?",Boolean.class,orderId.toString(),businessId.toString());
        if("COMPLETED".equals(next)) fulfillOrder(userId,businessId,current,reservedOnlineOrder);
        if("CANCELLED".equals(next)&&reservedOnlineOrder) releaseOnlineOrder(userId,businessId,current);
        jdbc.update("UPDATE customer_orders SET status=? WHERE id=? AND business_id=?",next,orderId.toString(),businessId.toString());
        activity.record(businessId,userId,"ORDER_STATUS_CHANGED","ORDER",orderId,"Changed order "+current.orderNumber()+" to "+next);
        customerNotifications.publish(businessId,orderId,"Order "+current.orderNumber()+" updated","The business updated your order status to "+next.toLowerCase()+".");
        return new CustomerOrder(current.id(),current.branchId(),current.customerId(),current.orderNumber(),next,current.total(),current.paidTotal(),current.createdAt(),current.fulfilledSaleId(),current.deliveryMethod(),current.deliveryAddress());
    }

    @Transactional
    public void cancelReversedStorefrontOrder(UUID businessId,UUID orderId,UUID reversalId,UUID actorUserId,BigDecimal refundedAmount) {
        CustomerOrder current=jdbc.query("SELECT o.id,o.branch_id,o.customer_id,o.order_number,o.status,o.total,o.paid_total,o.created_at,(SELECT s.id FROM sales s WHERE s.customer_order_id=o.id),o.delivery_method,o.delivery_address FROM customer_orders o WHERE o.id=? AND o.business_id=? AND o.storefront_token IS NOT NULL FOR UPDATE",
                (rs,n)->new CustomerOrder(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getString(4),rs.getString(5),rs.getBigDecimal(6),rs.getBigDecimal(7),rs.getTimestamp(8).toInstant(),rs.getString(9)==null?null:UUID.fromString(rs.getString(9)),rs.getString(10),rs.getString(11)),orderId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Storefront order not found"));
        Integer confirmed=jdbc.queryForObject("SELECT COUNT(*) FROM mpesa_reversals r JOIN payment_transactions p ON p.id=r.payment_transaction_id WHERE r.id=? AND r.business_id=? AND p.order_id=? AND r.status='SUCCEEDED' AND p.status='REFUNDED'",Integer.class,reversalId.toString(),businessId.toString(),orderId.toString());
        if(confirmed==0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Only a confirmed Daraja reversal can cancel this order");
        if(!List.of("OPEN","CONFIRMED","PROCESSING").contains(current.status()))throw new ResponseStatusException(HttpStatus.CONFLICT,"The reversed storefront order is no longer cancellable");
        releaseOnlineOrder(actorUserId,businessId,current);
        jdbc.update("UPDATE customer_orders SET status='CANCELLED',paid_total=GREATEST(paid_total-?,0) WHERE id=? AND business_id=?",refundedAmount,orderId.toString(),businessId.toString());
    }
    public List<Payment> payments(UUID userId, UUID businessId) {
        requireMember(userId,businessId);
        permissions.require(userId,businessId,"MANAGE_PAYMENTS");
        String role=roleFor(userId,businessId);
        return jdbc.query("SELECT id,branch_id,payment_type,payment_method,amount,reference_id,created_at FROM business_payments WHERE business_id=? AND (?='OWNER' OR EXISTS (SELECT 1 FROM business_membership_branches mb WHERE mb.business_id=business_payments.business_id AND mb.branch_id=business_payments.branch_id AND mb.user_id=?)) ORDER BY created_at DESC LIMIT 100",
                (rs,n)->new Payment(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getBigDecimal(5),UUID.fromString(rs.getString(6)),rs.getTimestamp(7).toInstant()),businessId.toString(),role,userId.toString());
    }
    @Transactional
    public CustomerOrder recordOrderPayment(UUID userId,UUID businessId,UUID orderId,OperationsController.OrderPaymentRequest input) {
        permissions.require(userId,businessId,"MANAGE_PAYMENTS");
        CustomerOrder order=jdbc.query("SELECT o.id,o.branch_id,o.customer_id,o.order_number,o.status,o.total,o.paid_total,o.created_at,(SELECT s.id FROM sales s WHERE s.customer_order_id=o.id),o.delivery_method,o.delivery_address FROM customer_orders o WHERE o.id=? AND o.business_id=? FOR UPDATE",
                (rs,n)->new CustomerOrder(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getString(4),rs.getString(5),rs.getBigDecimal(6),rs.getBigDecimal(7),rs.getTimestamp(8).toInstant(),rs.getString(9)==null?null:UUID.fromString(rs.getString(9)),rs.getString(10),rs.getString(11)),orderId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Order not found"));
        requireBranch(userId,businessId,order.branchId());
        if(List.of("CANCELLED","RETURNED").contains(order.status())) throw new ResponseStatusException(HttpStatus.CONFLICT,"This order cannot accept payment");
        if(jdbc.queryForObject("SELECT COUNT(*) FROM payment_transactions WHERE business_id=? AND order_id=? AND status='PENDING'",Integer.class,businessId.toString(),orderId.toString())>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"An M-Pesa payment is pending; reconcile it before recording another payment");
        String method=input.method().trim().toUpperCase();
        if(!List.of("CASH","CARD","DIGITAL").contains(method)) throw badRequest("Payment method must be CASH, CARD, or DIGITAL");
        String setting=switch(method){case "CASH"->"accept_cash";case "CARD"->"accept_card";default->"accept_digital";};
        if(!Boolean.TRUE.equals(jdbc.queryForObject("SELECT "+setting+" FROM businesses WHERE id=?",Boolean.class,businessId.toString()))) throw new ResponseStatusException(HttpStatus.CONFLICT,"This payment method is disabled for the business");
        BigDecimal paid=order.paidTotal().add(input.amount()).setScale(2,java.math.RoundingMode.HALF_UP);
        if(paid.compareTo(order.total())>0) throw new ResponseStatusException(HttpStatus.CONFLICT,"Payment exceeds the order balance");
        UUID paymentId=UUID.randomUUID();jdbc.update("INSERT INTO business_payments (id,business_id,branch_id,payment_type,payment_method,amount,reference_id,recorded_by) VALUES (?,?,?,'ORDER',?,?,?,?)",paymentId.toString(),businessId.toString(),order.branchId().toString(),method,input.amount(),order.id().toString(),userId.toString());
        jdbc.update("UPDATE customer_orders SET paid_total=? WHERE id=? AND business_id=?",paid,order.id().toString(),businessId.toString());
        activity.record(businessId,userId,"ORDER_PAYMENT_RECORDED","ORDER",order.id(),"Recorded "+method+" payment of "+input.amount().toPlainString()+" for "+order.orderNumber());
        customerNotifications.publish(businessId,order.id(),"Order payment received",order.orderNumber()+" payment has been recorded by the business.");
        notifications.publish(businessId,order.branchId(),"PAYMENT","ORDER_PAYMENT_RECEIVED","Order payment received",order.orderNumber()+" · "+input.amount().toPlainString(),paymentId);
        return new CustomerOrder(order.id(),order.branchId(),order.customerId(),order.orderNumber(),order.status(),order.total(),paid,order.createdAt(),order.fulfilledSaleId(),order.deliveryMethod(),order.deliveryAddress());
    }
    @Transactional
    public PurchaseOrder createPurchase(UUID userId, UUID businessId, OperationsController.PurchaseRequest input) {
        permissions.require(userId,businessId,"MANAGE_INVENTORY");
        requireBranch(userId,businessId,input.branchId());
        if(jdbc.queryForObject("SELECT COUNT(*) FROM inventory_suppliers WHERE id=? AND business_id=?",Integer.class,input.supplierId().toString(),businessId.toString())==0) throw notFound("Supplier not found");
        UUID id=UUID.randomUUID(); String number="PO-"+id.toString().substring(0,8).toUpperCase(); Instant now=Instant.now();
        BigDecimal total=input.lines().stream().map(line->line.quantity().multiply(line.unitCost())).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2,java.math.RoundingMode.HALF_UP);
        jdbc.update("INSERT INTO purchase_orders (id,business_id,branch_id,supplier_id,order_number,status,total,created_by,created_at) VALUES (?,?,?,?,?,'DRAFT',?,?,?)",
                id.toString(),businessId.toString(),input.branchId().toString(),input.supplierId().toString(),number,total,userId.toString(),Timestamp.from(now));
        List<PurchaseLineSummary> lines=new java.util.ArrayList<>();
        for(OperationsController.PurchaseLine line:input.lines()) {
            if(jdbc.queryForObject("SELECT COUNT(*) FROM inventory_variants WHERE id=? AND business_id=?",Integer.class,line.variantId().toString(),businessId.toString())==0) throw notFound("Purchase product not found");
            UUID itemId=UUID.randomUUID();
            jdbc.update("INSERT INTO purchase_order_items (id,purchase_order_id,business_id,variant_id,quantity,unit_cost) VALUES (?,?,?,?,?,?)",
                    itemId.toString(),id.toString(),businessId.toString(),line.variantId().toString(),line.quantity(),line.unitCost());
            lines.add(new PurchaseLineSummary(itemId,line.variantId(),line.quantity(),BigDecimal.ZERO,BigDecimal.ZERO,line.unitCost()));
        }
        activity.record(businessId,userId,"PURCHASE_CREATED","PURCHASE_ORDER",id,"Created purchase "+number+" for "+total.toPlainString());
        return purchaseOrder(businessId,id);
    }
    public List<PurchaseOrder> purchaseOrders(UUID userId, UUID businessId) {
        requireMember(userId,businessId);
        String role=roleFor(userId,businessId);
        List<UUID> ids=jdbc.query("SELECT id FROM purchase_orders WHERE business_id=? AND status<>'CANCELLED' AND (?='OWNER' OR EXISTS (SELECT 1 FROM business_membership_branches mb WHERE mb.business_id=purchase_orders.business_id AND mb.branch_id=purchase_orders.branch_id AND mb.user_id=?)) ORDER BY created_at DESC LIMIT 100",(rs,n)->UUID.fromString(rs.getString(1)),businessId.toString(),role,userId.toString());
        return ids.stream().map(id->purchaseOrder(businessId,id)).toList();
    }
    @Transactional
    public PurchaseOrder approvePurchase(UUID userId, UUID businessId, UUID purchaseOrderId) {
        permissions.require(userId,businessId,"MANAGE_INVENTORY");
        PurchaseHeader header=jdbc.query("SELECT branch_id,supplier_id,order_number,status,total,created_at FROM purchase_orders WHERE id=? AND business_id=? FOR UPDATE",
                (rs,n)->new PurchaseHeader(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getBigDecimal(5),rs.getTimestamp(6).toInstant()),purchaseOrderId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Purchase order not found"));
        requireBranch(userId,businessId,header.branchId());
        if(!"DRAFT".equals(header.status())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Only draft purchases can be approved");
        jdbc.update("UPDATE purchase_orders SET status='APPROVED' WHERE id=? AND business_id=?",purchaseOrderId.toString(),businessId.toString());
        activity.record(businessId,userId,"PURCHASE_APPROVED","PURCHASE_ORDER",purchaseOrderId,"Approved purchase "+header.number());
        List<PurchaseLineSummary> lines=jdbc.query("SELECT id,variant_id,quantity,received_quantity,unit_cost FROM purchase_order_items WHERE purchase_order_id=? ORDER BY id",
                (rs,n)->new PurchaseLineSummary(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getBigDecimal(3),rs.getBigDecimal(4),BigDecimal.ZERO,rs.getBigDecimal(5)),purchaseOrderId.toString());
        return purchaseOrder(businessId,purchaseOrderId);
    }
    @Transactional
    public PurchaseOrder receivePurchase(UUID userId, UUID businessId, UUID purchaseOrderId, OperationsController.PurchaseReceiptRequest input) {
        permissions.require(userId,businessId,"MANAGE_INVENTORY");
        PurchaseHeader header=jdbc.query("SELECT branch_id,supplier_id,order_number,status,total,created_at FROM purchase_orders WHERE id=? AND business_id=? FOR UPDATE",
                (rs,n)->new PurchaseHeader(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getBigDecimal(5),rs.getTimestamp(6).toInstant()),purchaseOrderId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Purchase order not found"));
        if(!"APPROVED".equals(header.status())&& !"PARTIALLY_RECEIVED".equals(header.status())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Approve this purchase before receiving its stock");
        requireBranch(userId,businessId,header.branchId());
        java.util.Set<UUID> uniqueItems=new java.util.HashSet<>();
        for(OperationsController.PurchaseReceiptLine line:input.lines()) {
            if(!uniqueItems.add(line.purchaseOrderItemId())) throw badRequest("List each purchase line once per receipt");
            PurchaseItem item=jdbc.query("SELECT poi.variant_id,poi.quantity,poi.received_quantity,v.batch_tracked,v.serial_tracked FROM purchase_order_items poi JOIN inventory_variants v ON v.id=poi.variant_id AND v.business_id=poi.business_id WHERE poi.id=? AND poi.purchase_order_id=? AND poi.business_id=? FOR UPDATE",
                    (rs,n)->new PurchaseItem(UUID.fromString(rs.getString(1)),rs.getBigDecimal(2),rs.getBigDecimal(3),rs.getBoolean(4),rs.getBoolean(5)),line.purchaseOrderItemId().toString(),purchaseOrderId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Purchase order line not found"));
            if(line.quantity().signum()<=0||item.received().add(line.quantity()).compareTo(item.ordered())>0) throw new ResponseStatusException(HttpStatus.CONFLICT,"Receipt quantity exceeds the outstanding purchase quantity");
            inventory.moveStock(userId,businessId,new InventoryService.StockInput(header.branchId(),item.variantId(),"RECEIVE",line.quantity(),"Purchase "+header.number(),header.supplierId(),line.batchNumber(),line.expiryDate(),line.serialNumbers()));
            if(item.batchTracked())jdbc.update("INSERT INTO purchase_receipt_batches(id,purchase_order_item_id,batch_number,received_quantity) VALUES(?,?,?,?) ON DUPLICATE KEY UPDATE received_quantity=received_quantity+VALUES(received_quantity)",UUID.randomUUID().toString(),line.purchaseOrderItemId().toString(),line.batchNumber().trim(),line.quantity());
            if(item.serialTracked())for(String serial:line.serialNumbers()){String serialId=jdbc.queryForObject("SELECT id FROM inventory_serials WHERE business_id=? AND branch_id=? AND variant_id=? AND supplier_id=? AND serial_number=?",String.class,businessId.toString(),header.branchId().toString(),item.variantId().toString(),header.supplierId().toString(),serial.trim());jdbc.update("INSERT INTO purchase_receipt_serials(id,purchase_order_item_id,inventory_serial_id) VALUES(?,?,?)",UUID.randomUUID().toString(),line.purchaseOrderItemId().toString(),serialId);}
            jdbc.update("UPDATE purchase_order_items SET received_quantity=received_quantity+? WHERE id=?",line.quantity(),line.purchaseOrderItemId().toString());
        }
        int outstanding=jdbc.queryForObject("SELECT COUNT(*) FROM purchase_order_items WHERE purchase_order_id=? AND received_quantity<quantity",Integer.class,purchaseOrderId.toString());
        String next=outstanding==0?"RECEIVED":"PARTIALLY_RECEIVED";
        jdbc.update("UPDATE purchase_orders SET status=?,received_at=COALESCE(received_at,CURRENT_TIMESTAMP(6)) WHERE id=? AND business_id=?",next,purchaseOrderId.toString(),businessId.toString());
        activity.record(businessId,userId,"PURCHASE_RECEIVED","PURCHASE_ORDER",purchaseOrderId,"Received stock for purchase "+header.number()+" ("+next+")");
        List<PurchaseLineSummary> lines=jdbc.query("SELECT id,variant_id,quantity,received_quantity,unit_cost FROM purchase_order_items WHERE purchase_order_id=? ORDER BY id",
                (rs,n)->new PurchaseLineSummary(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getBigDecimal(3),rs.getBigDecimal(4),BigDecimal.ZERO,rs.getBigDecimal(5)),purchaseOrderId.toString());
        return purchaseOrder(businessId,purchaseOrderId);
    }

    @Transactional
    public PurchaseOrder payPurchase(UUID userId,UUID businessId,UUID purchaseOrderId,OperationsController.PurchasePaymentRequest input){
        permissions.require(userId,businessId,"MANAGE_INVENTORY");
        permissions.require(userId,businessId,"MANAGE_PAYMENTS");
        PurchaseHeader header=jdbc.query("SELECT branch_id,supplier_id,order_number,status,total,created_at FROM purchase_orders WHERE id=? AND business_id=? FOR UPDATE",(rs,n)->new PurchaseHeader(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getBigDecimal(5),rs.getTimestamp(6).toInstant()),purchaseOrderId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Purchase order not found"));
        requireBranch(userId,businessId,header.branchId());
        if(!List.of("PARTIALLY_RECEIVED","RECEIVED").contains(header.status()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Receive supplier goods before recording a payment");
        BigDecimal received=jdbc.queryForObject("SELECT COALESCE(SUM((received_quantity-returned_quantity)*unit_cost),0) FROM purchase_order_items WHERE purchase_order_id=? AND business_id=?",BigDecimal.class,purchaseOrderId.toString(),businessId.toString()).setScale(2,java.math.RoundingMode.HALF_UP);
        BigDecimal paid=jdbc.queryForObject("SELECT paid_total FROM purchase_orders WHERE id=? AND business_id=?",BigDecimal.class,purchaseOrderId.toString(),businessId.toString());BigDecimal applied=jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM supplier_credit_applications WHERE business_id=? AND target_purchase_order_id=?",BigDecimal.class,businessId.toString(),purchaseOrderId.toString());BigDecimal balance=received.subtract(paid).subtract(applied);
        if(input.amount().signum()<=0||input.amount().compareTo(balance)>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Supplier payment exceeds the received and unpaid balance of "+balance.toPlainString());
        String method=input.method().trim().toUpperCase(java.util.Locale.ROOT);if(!List.of("CASH","BANK","MPESA","CARD","DIGITAL").contains(method))throw badRequest("Payment method must be CASH, BANK, MPESA, CARD, or DIGITAL");
        BigDecimal next=paid.add(input.amount());jdbc.update("UPDATE purchase_orders SET paid_total=? WHERE id=? AND business_id=?",next,purchaseOrderId.toString(),businessId.toString());
        jdbc.update("INSERT INTO business_payments(id,business_id,branch_id,payment_type,payment_method,amount,reference_id,recorded_by,external_reference) VALUES(?,?,?,'PURCHASE',?,?,?,?,?)",UUID.randomUUID().toString(),businessId.toString(),header.branchId().toString(),method,input.amount(),purchaseOrderId.toString(),userId.toString(),blankToNull(input.paymentReference()));
        activity.record(businessId,userId,"SUPPLIER_PAYMENT_RECORDED","PURCHASE_ORDER",purchaseOrderId,"Recorded supplier payment of "+input.amount().toPlainString()+" for "+header.number());
        return purchaseOrder(businessId,purchaseOrderId);
    }
    @Transactional
    public PurchaseOrder returnPurchase(UUID userId,UUID businessId,UUID purchaseOrderId,OperationsController.PurchaseReturnRequest input){
        permissions.require(userId,businessId,"MANAGE_INVENTORY");
        PurchaseHeader header=jdbc.query("SELECT branch_id,supplier_id,order_number,status,total,created_at FROM purchase_orders WHERE id=? AND business_id=? FOR UPDATE",(rs,n)->new PurchaseHeader(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getBigDecimal(5),rs.getTimestamp(6).toInstant()),purchaseOrderId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Purchase order not found"));
        requireBranch(userId,businessId,header.branchId());
        if(!List.of("PARTIALLY_RECEIVED","RECEIVED").contains(header.status()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Receive supplier goods before returning them");
        java.util.Set<UUID> seen=new java.util.HashSet<>();java.util.List<PreparedSupplierReturn> prepared=new java.util.ArrayList<>();BigDecimal totalCredit=BigDecimal.ZERO;
        for(OperationsController.PurchaseReturnLine line:input.lines()){
            if(!seen.add(line.purchaseOrderItemId()))throw badRequest("List each purchase line once per return");
            SupplierReturnLine poLine=jdbc.query("SELECT poi.variant_id,poi.received_quantity,poi.returned_quantity,poi.unit_cost,v.batch_tracked,v.serial_tracked FROM purchase_order_items poi JOIN inventory_variants v ON v.id=poi.variant_id AND v.business_id=poi.business_id WHERE poi.id=? AND poi.purchase_order_id=? AND poi.business_id=? FOR UPDATE",(rs,n)->new SupplierReturnLine(UUID.fromString(rs.getString(1)),rs.getBigDecimal(2),rs.getBigDecimal(3),rs.getBigDecimal(4),rs.getBoolean(5),rs.getBoolean(6)),line.purchaseOrderItemId().toString(),purchaseOrderId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Purchase order line not found"));
            if(line.quantity().signum()<=0||poLine.returned().add(line.quantity()).compareTo(poLine.received())>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Return quantity exceeds the quantity received and not yet returned");
            String batch=blankToNull(line.batchNumber());List<String> serials=line.serialNumbers()==null?List.of():line.serialNumbers().stream().map(String::trim).toList();
            if(poLine.batchTracked()&&(batch==null||!serials.isEmpty()))throw badRequest("Return batch-tracked stock by batch number");
            if(poLine.serialTracked()&&(batch!=null||line.quantity().stripTrailingZeros().scale()>0||serials.size()!=line.quantity().intValue()||serials.stream().distinct().count()!=serials.size()))throw badRequest("Return serialized stock with one unique serial number per unit");
            if(!poLine.batchTracked()&&!poLine.serialTracked()&&(batch!=null||!serials.isEmpty()))throw badRequest("This product does not use batch or serial tracking");
            List<String> serialIds=new java.util.ArrayList<>();
            if(poLine.serialTracked())for(String serial:serials){String serialId=jdbc.query("SELECT s.id FROM purchase_receipt_serials prs JOIN inventory_serials s ON s.id=prs.inventory_serial_id WHERE prs.purchase_order_item_id=? AND s.business_id=? AND s.branch_id=? AND s.variant_id=? AND s.supplier_id=? AND s.serial_number=? AND s.status='IN_STOCK' FOR UPDATE",(rs,n)->rs.getString(1),line.purchaseOrderItemId().toString(),businessId.toString(),header.branchId().toString(),poLine.variantId().toString(),header.supplierId().toString(),serial).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"Serial was not received on this purchase line or is no longer available"));serialIds.add(serialId);}
            String batchTraceId=null;if(poLine.batchTracked()){batchTraceId=jdbc.query("SELECT id FROM purchase_receipt_batches WHERE purchase_order_item_id=? AND batch_number=? AND received_quantity-returned_quantity>=? FOR UPDATE",(rs,n)->rs.getString(1),line.purchaseOrderItemId().toString(),batch,line.quantity()).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"This purchase line has no remaining quantity for that batch"));}
            BigDecimal credit=line.quantity().multiply(poLine.unitCost()).setScale(2,java.math.RoundingMode.HALF_UP);prepared.add(new PreparedSupplierReturn(line.purchaseOrderItemId(),poLine.variantId(),line.quantity(),poLine.unitCost(),credit,batch,batchTraceId,serialIds,poLine.batchTracked(),poLine.serialTracked()));totalCredit=totalCredit.add(credit);
        }
        UUID returnId=UUID.randomUUID();String returnNumber="SR-"+returnId.toString().substring(0,8).toUpperCase();Instant now=Instant.now();totalCredit=totalCredit.setScale(2,java.math.RoundingMode.HALF_UP);
        jdbc.update("INSERT INTO supplier_returns(id,business_id,branch_id,purchase_order_id,supplier_id,return_number,credit_amount,reason,supplier_credit_reference,processed_by,created_at) VALUES(?,?,?,?,?,?,?,?,?,?,?)",returnId.toString(),businessId.toString(),header.branchId().toString(),purchaseOrderId.toString(),header.supplierId().toString(),returnNumber,totalCredit,input.reason().trim(),blankToNull(input.creditReference()),userId.toString(),Timestamp.from(now));
        for(PreparedSupplierReturn line:prepared){
            UUID returnItemId=UUID.randomUUID();jdbc.update("INSERT INTO supplier_return_items(id,return_id,purchase_order_item_id,variant_id,quantity,unit_cost,credit_amount,batch_number) VALUES(?,?,?,?,?,?,?,?)",returnItemId.toString(),returnId.toString(),line.purchaseOrderItemId().toString(),line.variantId().toString(),line.quantity(),line.unitCost(),line.creditAmount(),line.batchNumber());
            jdbc.update("UPDATE purchase_order_items SET returned_quantity=returned_quantity+? WHERE id=?",line.quantity(),line.purchaseOrderItemId().toString());
            if(line.batchTracked()){int changed=jdbc.update("UPDATE inventory_batches SET quantity=quantity-? WHERE business_id=? AND branch_id=? AND variant_id=? AND supplier_id=? AND batch_number=? AND quantity>=?",line.quantity(),businessId.toString(),header.branchId().toString(),line.variantId().toString(),header.supplierId().toString(),line.batchNumber(),line.quantity());if(changed!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"Batch stock changed while recording this return");int traced=jdbc.update("UPDATE purchase_receipt_batches SET returned_quantity=returned_quantity+? WHERE id=? AND received_quantity-returned_quantity>=?",line.quantity(),line.batchTraceId(),line.quantity());if(traced!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"Batch receipt quantity changed while recording this return");}
            for(String serialId:line.serialIds()){jdbc.update("INSERT INTO supplier_return_serials(id,return_item_id,inventory_serial_id) VALUES(?,?,?)",UUID.randomUUID().toString(),returnItemId.toString(),serialId);int changed=jdbc.update("UPDATE inventory_serials SET status='RETURNED' WHERE id=? AND status='IN_STOCK'",serialId);if(changed!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"Serial stock changed while recording this return");}
            BigDecimal current=jdbc.query("SELECT quantity FROM branch_stock WHERE business_id=? AND branch_id=? AND variant_id=? FOR UPDATE",(rs,n)->rs.getBigDecimal(1),businessId.toString(),header.branchId().toString(),line.variantId().toString()).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"Stock balance is missing"));
            BigDecimal next=current.subtract(line.quantity());if(next.signum()<0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Returned stock is no longer available at this branch");jdbc.update("UPDATE branch_stock SET quantity=? WHERE business_id=? AND branch_id=? AND variant_id=?",next,businessId.toString(),header.branchId().toString(),line.variantId().toString());
            jdbc.update("INSERT INTO stock_movements(id,business_id,branch_id,variant_id,movement_type,quantity_delta,quantity_after,reason,supplier_id,created_by,created_at) VALUES(?,?,?,?,'SUPPLIER_RETURN',?,?,?,?,?,?)",UUID.randomUUID().toString(),businessId.toString(),header.branchId().toString(),line.variantId().toString(),line.quantity().negate(),next,"Supplier return "+returnNumber+": "+input.reason().trim(),header.supplierId().toString(),userId.toString(),Timestamp.from(now));
        }
        jdbc.update("INSERT INTO business_payments(id,business_id,branch_id,payment_type,payment_method,amount,reference_id,recorded_by,external_reference) VALUES(?,?,?,'SUPPLIER_CREDIT','CREDIT',?,?,?,?)",UUID.randomUUID().toString(),businessId.toString(),header.branchId().toString(),totalCredit,returnId.toString(),userId.toString(),blankToNull(input.creditReference()));
        activity.record(businessId,userId,"SUPPLIER_RETURN_RECORDED","SUPPLIER_RETURN",returnId,"Recorded supplier return "+returnNumber+" for credit "+totalCredit.toPlainString());
        return purchaseOrder(businessId,purchaseOrderId);
    }
    @Transactional
    public PurchaseOrder applySupplierCredit(UUID userId,UUID businessId,UUID targetPurchaseOrderId,OperationsController.SupplierCreditApplicationRequest input){
        permissions.require(userId,businessId,"MANAGE_INVENTORY");
        permissions.require(userId,businessId,"MANAGE_PAYMENTS");
        if(targetPurchaseOrderId.equals(input.sourcePurchaseOrderId()))throw badRequest("Apply a supplier credit to a different purchase order");
        List<CreditPurchaseHeader> headers=jdbc.query("SELECT id,branch_id,supplier_id,order_number,status,paid_total FROM purchase_orders WHERE business_id=? AND id IN (?,?) ORDER BY id FOR UPDATE",(rs,n)->new CreditPurchaseHeader(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getString(4),rs.getString(5),rs.getBigDecimal(6)),businessId.toString(),targetPurchaseOrderId.toString(),input.sourcePurchaseOrderId().toString());
        if(headers.size()!=2)throw notFound("Source or target purchase order not found");CreditPurchaseHeader target=headers.stream().filter(h->h.id().equals(targetPurchaseOrderId)).findFirst().orElseThrow(()->notFound("Target purchase not found"));CreditPurchaseHeader source=headers.stream().filter(h->h.id().equals(input.sourcePurchaseOrderId())).findFirst().orElseThrow(()->notFound("Source credit not found"));
        requireBranch(userId,businessId,target.branchId());requireBranch(userId,businessId,source.branchId());
        if(!source.supplierId().equals(target.supplierId()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Supplier credits can only be applied to another purchase from the same supplier");
        if(!List.of("PARTIALLY_RECEIVED","RECEIVED").contains(source.status())||!List.of("PARTIALLY_RECEIVED","RECEIVED").contains(target.status()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Both purchase orders must have received supplier goods");
        BigDecimal sourceReceived=netReceivedCost(businessId,source.id());BigDecimal sourceReturns=returnCreditTotal(businessId,source.id());BigDecimal appliedFromSource=jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM supplier_credit_applications WHERE business_id=? AND source_purchase_order_id=?",BigDecimal.class,businessId.toString(),source.id().toString());BigDecimal availableCredit=sourceReturns.add(source.paidTotal()).subtract(sourceReceived).subtract(appliedFromSource).max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP);
        BigDecimal targetReceived=netReceivedCost(businessId,target.id());BigDecimal targetReturns=returnCreditTotal(businessId,target.id());BigDecimal targetApplied=jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM supplier_credit_applications WHERE business_id=? AND target_purchase_order_id=?",BigDecimal.class,businessId.toString(),target.id().toString());BigDecimal payable=targetReceived.subtract(targetReturns).subtract(target.paidTotal()).subtract(targetApplied).max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP);
        if(input.amount().signum()<=0||input.amount().compareTo(availableCredit)>0||input.amount().compareTo(payable)>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Credit application exceeds the available supplier credit or target payable balance");
        UUID applicationId=UUID.randomUUID();jdbc.update("INSERT INTO supplier_credit_applications(id,business_id,supplier_id,source_purchase_order_id,target_purchase_order_id,amount,applied_by) VALUES(?,?,?,?,?,?,?)",applicationId.toString(),businessId.toString(),source.supplierId().toString(),source.id().toString(),target.id().toString(),input.amount(),userId.toString());
        jdbc.update("INSERT INTO business_payments(id,business_id,branch_id,payment_type,payment_method,amount,reference_id,recorded_by,external_reference) VALUES(?,?,?,'SUPPLIER_CREDIT','CREDIT',?,?,?,?)",UUID.randomUUID().toString(),businessId.toString(),target.branchId().toString(),input.amount(),applicationId.toString(),userId.toString(),"Applied from "+source.number());
        activity.record(businessId,userId,"SUPPLIER_CREDIT_APPLIED","PURCHASE_ORDER",target.id(),"Applied supplier credit "+input.amount().toPlainString()+" from "+source.number()+" to "+target.number());
        return purchaseOrder(businessId,target.id());
    }
    private BigDecimal netReceivedCost(UUID businessId,UUID orderId){return jdbc.queryForObject("SELECT COALESCE(SUM(received_quantity*unit_cost),0) FROM purchase_order_items WHERE business_id=? AND purchase_order_id=?",BigDecimal.class,businessId.toString(),orderId.toString()).setScale(2,java.math.RoundingMode.HALF_UP);}
    private BigDecimal returnCreditTotal(UUID businessId,UUID orderId){return jdbc.queryForObject("SELECT COALESCE(SUM(credit_amount),0) FROM supplier_returns WHERE business_id=? AND purchase_order_id=?",BigDecimal.class,businessId.toString(),orderId.toString()).setScale(2,java.math.RoundingMode.HALF_UP);}
    private PurchaseOrder purchaseOrder(UUID businessId,UUID orderId){
        PurchaseSnapshot h=jdbc.query("SELECT branch_id,supplier_id,order_number,status,total,paid_total,created_at FROM purchase_orders WHERE id=? AND business_id=?",(rs,n)->new PurchaseSnapshot(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getBigDecimal(5),rs.getBigDecimal(6),rs.getTimestamp(7).toInstant()),orderId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Purchase order not found"));
        List<PurchaseLineSummary> lines=jdbc.query("SELECT id,variant_id,quantity,received_quantity,returned_quantity,unit_cost FROM purchase_order_items WHERE purchase_order_id=? AND business_id=? ORDER BY id",(rs,n)->new PurchaseLineSummary(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getBigDecimal(3),rs.getBigDecimal(4),rs.getBigDecimal(5),rs.getBigDecimal(6)),orderId.toString(),businessId.toString());
        BigDecimal received=lines.stream().map(line->line.receivedQuantity().multiply(line.unitCost())).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2,java.math.RoundingMode.HALF_UP);
        BigDecimal returned=returnCreditTotal(businessId,orderId);BigDecimal appliedTo=jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM supplier_credit_applications WHERE business_id=? AND target_purchase_order_id=?",BigDecimal.class,businessId.toString(),orderId.toString());BigDecimal appliedFrom=jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM supplier_credit_applications WHERE business_id=? AND source_purchase_order_id=?",BigDecimal.class,businessId.toString(),orderId.toString());
        BigDecimal net=received.subtract(returned);BigDecimal balance=net.subtract(h.paidTotal()).subtract(appliedTo).max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP);BigDecimal credit=returned.add(h.paidTotal()).subtract(received).subtract(appliedFrom).max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP);
        return new PurchaseOrder(orderId,h.branchId(),h.supplierId(),h.number(),h.status(),h.total(),received,returned,h.paidTotal(),balance,credit,h.createdAt(),lines);
    }
    @Transactional
    public SaleReturn returnSale(UUID userId, UUID businessId, UUID saleId, OperationsController.ReturnRequest input) {
        permissions.require(userId,businessId,"MANAGE_ORDERS");
        permissions.require(userId,businessId,"MANAGE_PAYMENTS");
        SaleBranch sale=jdbc.query("SELECT branch_id,total,payment_method FROM sales WHERE id=? AND business_id=? FOR UPDATE",
                (rs,n)->new SaleBranch(UUID.fromString(rs.getString(1)),rs.getBigDecimal(2),rs.getString(3)),saleId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Sale not found"));
        requireBranch(userId,businessId,sale.branchId());
        UUID returnId=UUID.randomUUID(); Instant now=Instant.now(); BigDecimal refund=BigDecimal.ZERO;
        List<ReturnDetail> details=new java.util.ArrayList<>();
        java.util.Set<UUID> uniqueItems=new java.util.HashSet<>();
        for(OperationsController.ReturnLine line:input.lines()) {
            if(!uniqueItems.add(line.saleItemId())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"List each returned sale item once");
            ReturnDetail item=jdbc.query("SELECT si.variant_id,si.quantity,si.line_total,v.batch_tracked,v.serial_tracked FROM sale_items si JOIN inventory_variants v ON v.id=si.variant_id WHERE si.id=? AND si.sale_id=? AND si.business_id=? FOR UPDATE",
                    (rs,n)->new ReturnDetail(UUID.fromString(rs.getString(1)),rs.getBigDecimal(2),rs.getBigDecimal(3),rs.getBoolean(4),rs.getBoolean(5),line.saleItemId(),line.quantity(),new java.util.ArrayList<>(),new java.util.ArrayList<>()),line.saleItemId().toString(),saleId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Sale item not found"));
            BigDecimal already=jdbc.queryForObject("SELECT COALESCE(SUM(sri.quantity),0) FROM sale_return_items sri JOIN sale_returns sr ON sr.id=sri.return_id WHERE sr.business_id=? AND sri.sale_item_id=?",BigDecimal.class,businessId.toString(),line.saleItemId().toString());
            if(line.quantity().signum()<=0||already.add(line.quantity()).compareTo(item.soldQuantity())>0) throw new ResponseStatusException(HttpStatus.CONFLICT,"Return quantity exceeds the unreturned quantity");
            List<String> serials=line.serialNumbers()==null?List.of():line.serialNumbers();
            List<OperationsController.BatchReturn> requestedBatches=line.batches()==null?List.of():line.batches();
            if(item.batchTracked()) {
                if(!serials.isEmpty()||requestedBatches.isEmpty()||requestedBatches.stream().map(OperationsController.BatchReturn::quantity).reduce(BigDecimal.ZERO,BigDecimal::add).compareTo(line.quantity())!=0)
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Return the quantity against its original batch number(s)");
                java.util.Set<String> uniqueBatches=new java.util.HashSet<>();
                for(OperationsController.BatchReturn batch:requestedBatches) {
                    if(batch.batchNumber()==null||!uniqueBatches.add(batch.batchNumber())) throw badRequest("List each returned batch once");
                    if(batch.quantity().signum()<=0) throw badRequest("Batch return quantity must be positive");
                    BatchRestore allocation=jdbc.query("SELECT id,batch_number,quantity FROM sale_item_batch_allocations WHERE sale_item_id=? AND batch_number=? FOR UPDATE",
                            (rs,n)->new BatchRestore(UUID.fromString(rs.getString(1)),rs.getString(2),rs.getBigDecimal(3)),line.saleItemId().toString(),batch.batchNumber()).stream().findFirst().orElseThrow(()->notFound("That batch was not part of this sale item"));
                    BigDecimal prior=jdbc.queryForObject("SELECT COALESCE(SUM(quantity),0) FROM sale_return_batch_allocations WHERE sale_batch_allocation_id=?",BigDecimal.class,allocation.id().toString());
                    if(prior.add(batch.quantity()).compareTo(allocation.quantity())>0) throw new ResponseStatusException(HttpStatus.CONFLICT,"Return quantity exceeds the unreturned quantity from batch "+batch.batchNumber());
                    item.batchRestores().add(new BatchRestore(allocation.id(),allocation.batchNumber(),batch.quantity()));
                }
            } else if(item.serialTracked()) {
                if(!requestedBatches.isEmpty()||line.quantity().stripTrailingZeros().scale()>0||serials.size()!=line.quantity().intValue())
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Return one original serial/IMEI for each unit");
                java.util.Set<String> uniqueSerials=new java.util.HashSet<>();
                for(String serial:serials) {
                    if(serial==null||serial.isBlank()||!uniqueSerials.add(serial.trim())) throw badRequest("Serial/IMEI values must be present and unique");
                    if(jdbc.queryForObject("SELECT COUNT(*) FROM sale_item_serial_allocations WHERE sale_item_id=? AND serial_number=?",Integer.class,line.saleItemId().toString(),serial.trim())==0)
                        throw notFound("That serial/IMEI was not part of this sale item");
                    if(jdbc.query("SELECT id FROM inventory_serials WHERE business_id=? AND branch_id=? AND variant_id=? AND serial_number=? AND status='SOLD' AND sale_id=? FOR UPDATE",(rs,n)->rs.getString(1),businessId.toString(),sale.branchId().toString(),item.variantId().toString(),serial.trim(),saleId.toString()).isEmpty())
                        throw new ResponseStatusException(HttpStatus.CONFLICT,"Serial/IMEI is no longer sold under this receipt");
                    if(jdbc.queryForObject("SELECT COUNT(*) FROM sale_return_serial_allocations WHERE sale_item_id=? AND serial_number=?",Integer.class,line.saleItemId().toString(),serial.trim())>0)
                        throw new ResponseStatusException(HttpStatus.CONFLICT,"That serial/IMEI has already been returned");
                    item.serials().add(serial.trim());
                }
            } else if(!serials.isEmpty()||!requestedBatches.isEmpty()) throw badRequest("This sale item does not use batch or serial tracking");
            BigDecimal priorRefund=jdbc.queryForObject("SELECT COALESCE(SUM(sri.refund_amount),0) FROM sale_return_items sri WHERE sri.sale_item_id=?",BigDecimal.class,line.saleItemId().toString());
            BigDecimal amount=already.add(line.quantity()).compareTo(item.soldQuantity())==0?item.lineTotal().subtract(priorRefund):item.lineTotal().multiply(line.quantity()).divide(item.soldQuantity(),2,java.math.RoundingMode.HALF_UP);
            item.setAmount(amount); refund=refund.add(amount); details.add(item);
        }
        refund=refund.setScale(2,java.math.RoundingMode.HALF_UP);
        jdbc.update("INSERT INTO sale_returns (id,business_id,branch_id,sale_id,refund_total,reason,processed_by,created_at) VALUES (?,?,?,?,?,?,?,?)",returnId.toString(),businessId.toString(),sale.branchId().toString(),saleId.toString(),refund,input.reason().trim(),userId.toString(),Timestamp.from(now));
        for(int i=0;i<input.lines().size();i++) {
            OperationsController.ReturnLine requested=input.lines().get(i); ReturnDetail item=details.get(i); UUID row=UUID.randomUUID();
            jdbc.update("INSERT INTO sale_return_items (id,return_id,sale_item_id,variant_id,quantity,refund_amount) VALUES (?,?,?,?,?,?)",row.toString(),returnId.toString(),requested.saleItemId().toString(),item.variantId().toString(),item.quantity(),item.amount());
            for(BatchRestore batch:item.batchRestores()) {
                jdbc.update("INSERT INTO sale_return_batch_allocations (return_item_id,sale_batch_allocation_id,quantity) VALUES (?,?,?)",row.toString(),batch.id().toString(),batch.quantity());
                int restored=jdbc.update("UPDATE inventory_batches SET quantity=quantity+? WHERE business_id=? AND branch_id=? AND variant_id=? AND batch_number=?",batch.quantity(),businessId.toString(),sale.branchId().toString(),item.variantId().toString(),batch.batchNumber());
                if(restored!=1) throw notFound("Original stock batch no longer exists");
            }
            for(String serial:item.serials()) {
                jdbc.update("INSERT INTO sale_return_serial_allocations (return_item_id,sale_item_id,serial_number) VALUES (?,?,?)",row.toString(),requested.saleItemId().toString(),serial);
                int restored=jdbc.update("UPDATE inventory_serials SET status='IN_STOCK',sale_id=NULL WHERE business_id=? AND branch_id=? AND variant_id=? AND serial_number=? AND status='SOLD' AND sale_id=?",businessId.toString(),sale.branchId().toString(),item.variantId().toString(),serial,saleId.toString());
                if(restored!=1) throw new ResponseStatusException(HttpStatus.CONFLICT,"Serial/IMEI status changed while processing return");
            }
            jdbc.update("INSERT INTO branch_stock (business_id,branch_id,variant_id,quantity) VALUES (?,?,?,?) ON DUPLICATE KEY UPDATE quantity=quantity+VALUES(quantity)",businessId.toString(),sale.branchId().toString(),item.variantId().toString(),item.quantity());
            BigDecimal balance=jdbc.queryForObject("SELECT quantity FROM branch_stock WHERE business_id=? AND branch_id=? AND variant_id=?",BigDecimal.class,businessId.toString(),sale.branchId().toString(),item.variantId().toString());
            jdbc.update("INSERT INTO stock_movements (id,business_id,branch_id,variant_id,movement_type,quantity_delta,quantity_after,reason,supplier_id,created_by,created_at) VALUES (?,?,?,?,'RETURN',?,?,?,NULL,?,?)",UUID.randomUUID().toString(),businessId.toString(),sale.branchId().toString(),item.variantId().toString(),item.quantity(),balance,"Return for sale "+saleId,userId.toString(),Timestamp.from(now));
        }
        String refundMethod="ORDER".equals(sale.paymentMethod())?"CASH":sale.paymentMethod();
        jdbc.update("INSERT INTO business_payments (id,business_id,branch_id,payment_type,payment_method,amount,reference_id,recorded_by,created_at) VALUES (?,?,?,'REFUND',?,?,?,?,?)",UUID.randomUUID().toString(),businessId.toString(),sale.branchId().toString(),refundMethod,refund,returnId.toString(),userId.toString(),Timestamp.from(now));
        notifications.publish(businessId,sale.branchId(),"PAYMENT","SALE_REFUNDED","Sale refund recorded","Refund "+refund.toPlainString()+" for sale "+saleId,returnId);
        activity.record(businessId,userId,"SALE_REFUNDED","SALE_RETURN",returnId,"Refunded "+refund.toPlainString()+" for sale "+saleId);
        BigDecimal returned=jdbc.queryForObject("SELECT COALESCE(SUM(refund_total),0) FROM sale_returns WHERE business_id=? AND sale_id=?",BigDecimal.class,businessId.toString(),saleId.toString());
        BigDecimal refundableMerchandise=jdbc.queryForObject("SELECT COALESCE(SUM(line_total),0) FROM sale_items WHERE business_id=? AND sale_id=?",BigDecimal.class,businessId.toString(),saleId.toString());
        boolean fullyReturned=returned.compareTo(refundableMerchandise)>=0;
        jdbc.update("UPDATE sales SET status=? WHERE business_id=? AND id=?",fullyReturned?"REFUNDED":"PARTIALLY_REFUNDED",businessId.toString(),saleId.toString());
        jdbc.update("UPDATE customer_orders SET status=? WHERE business_id=? AND id=(SELECT customer_order_id FROM sales WHERE business_id=? AND id=?) AND status IN ('COMPLETED','PARTIALLY_RETURNED')",fullyReturned?"RETURNED":"PARTIALLY_RETURNED",businessId.toString(),businessId.toString(),saleId.toString());
        return new SaleReturn(returnId,saleId,refund,now);
    }
    @Transactional
    public OrderReturn returnOrder(UUID userId, UUID businessId, UUID orderId, String reason) {
        permissions.require(userId,businessId,"MANAGE_ORDERS");
        permissions.require(userId,businessId,"MANAGE_PAYMENTS");
        CustomerOrder order=jdbc.query("SELECT o.id,o.branch_id,o.customer_id,o.order_number,o.status,o.total,o.paid_total,o.created_at,(SELECT s.id FROM sales s WHERE s.customer_order_id=o.id),o.delivery_method,o.delivery_address FROM customer_orders o WHERE o.id=? AND o.business_id=? FOR UPDATE",
                (rs,n)->new CustomerOrder(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getString(4),rs.getString(5),rs.getBigDecimal(6),rs.getBigDecimal(7),rs.getTimestamp(8).toInstant(),rs.getString(9)==null?null:UUID.fromString(rs.getString(9)),rs.getString(10),rs.getString(11)),orderId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Customer order not found"));
        requireBranch(userId,businessId,order.branchId());
        if(!"COMPLETED".equals(order.status())&& !"PARTIALLY_RETURNED".equals(order.status())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Only a completed order can be returned");
        List<OrderReturnLine> lines=jdbc.query("SELECT oi.id,oi.variant_id,oi.quantity,oi.unit_price,oi.line_total,v.batch_tracked,v.serial_tracked FROM customer_order_items oi JOIN inventory_variants v ON v.id=oi.variant_id AND v.business_id=oi.business_id WHERE oi.order_id=? AND oi.business_id=? FOR UPDATE",
                (rs,n)->new OrderReturnLine(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getBigDecimal(3),rs.getBigDecimal(4),rs.getBigDecimal(5),rs.getBoolean(6),rs.getBoolean(7),BigDecimal.ZERO,BigDecimal.ZERO),orderId.toString(),businessId.toString());
        BigDecimal refund=BigDecimal.ZERO;
        List<OrderReturnLine> outstanding=new java.util.ArrayList<>();
        for(OrderReturnLine line:lines) {
            if(line.batchTracked()||line.serialTracked()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Tracked customer orders must be returned against their POS receipt");
            BigDecimal returnedQty=jdbc.queryForObject("SELECT COALESCE(SUM(ri.quantity),0) FROM customer_order_return_items ri JOIN customer_order_returns r ON r.id=ri.return_id WHERE r.order_id=? AND ri.order_item_id=?",BigDecimal.class,orderId.toString(),line.itemId().toString());
            BigDecimal remaining=line.quantity().subtract(returnedQty);
            if(remaining.signum()>0) { BigDecimal alreadyRefunded=jdbc.queryForObject("SELECT COALESCE(SUM(refund_amount),0) FROM customer_order_return_items WHERE order_item_id=?",BigDecimal.class,line.itemId().toString()); BigDecimal amount=line.lineTotal().subtract(alreadyRefunded).max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP); outstanding.add(line.withReturn(remaining,amount)); refund=refund.add(amount); }
        }
        if(outstanding.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT,"This order has already been returned");
        UUID returnId=UUID.randomUUID(); Instant now=Instant.now(); refund=refund.setScale(2,java.math.RoundingMode.HALF_UP);
        jdbc.update("INSERT INTO customer_order_returns (id,business_id,branch_id,order_id,refund_total,reason,processed_by,created_at) VALUES (?,?,?,?,?,?,?,?)",returnId.toString(),businessId.toString(),order.branchId().toString(),orderId.toString(),refund,reason.trim(),userId.toString(),Timestamp.from(now));
        for(OrderReturnLine line:outstanding) {
            jdbc.update("INSERT INTO customer_order_return_items (id,return_id,order_item_id,variant_id,quantity,refund_amount) VALUES (?,?,?,?,?,?)",UUID.randomUUID().toString(),returnId.toString(),line.itemId().toString(),line.variantId().toString(),line.returnQuantity(),line.refundAmount());
            jdbc.update("INSERT INTO branch_stock (business_id,branch_id,variant_id,quantity) VALUES (?,?,?,?) ON DUPLICATE KEY UPDATE quantity=quantity+VALUES(quantity)",businessId.toString(),order.branchId().toString(),line.variantId().toString(),line.returnQuantity());
            BigDecimal balance=jdbc.queryForObject("SELECT quantity FROM branch_stock WHERE business_id=? AND branch_id=? AND variant_id=?",BigDecimal.class,businessId.toString(),order.branchId().toString(),line.variantId().toString());
            jdbc.update("INSERT INTO stock_movements (id,business_id,branch_id,variant_id,movement_type,quantity_delta,quantity_after,reason,supplier_id,created_by,created_at) VALUES (?,?,?,?,'RETURN',?,?,?,NULL,?,?)",UUID.randomUUID().toString(),businessId.toString(),order.branchId().toString(),line.variantId().toString(),line.returnQuantity(),balance,"Customer order return "+order.orderNumber(),userId.toString(),Timestamp.from(now));
        }
        jdbc.update("INSERT INTO business_payments (id,business_id,branch_id,payment_type,payment_method,amount,reference_id,recorded_by,created_at) VALUES (?,?,?,'REFUND','CASH',?,?,?,?)",UUID.randomUUID().toString(),businessId.toString(),order.branchId().toString(),refund,returnId.toString(),userId.toString(),Timestamp.from(now));
        notifications.publish(businessId,order.branchId(),"PAYMENT","ORDER_REFUNDED","Order refund recorded","Refund "+refund.toPlainString()+" for order "+order.orderNumber(),returnId);
        activity.record(businessId,userId,"ORDER_RETURNED","ORDER_RETURN",returnId,"Returned order "+order.orderNumber()+" and recorded refund "+refund.toPlainString());
        String next="RETURNED";
        jdbc.update("UPDATE customer_orders SET status=? WHERE id=? AND business_id=?",next,orderId.toString(),businessId.toString());
        return new OrderReturn(returnId,orderId,refund,next,now);
    }
    public List<WarrantyClaim> warrantyClaims(UUID userId, UUID businessId) {
        requireMember(userId,businessId); String role=roleFor(userId,businessId);
        return jdbc.query("SELECT wc.id,wc.branch_id,ser.serial_number,wc.sale_id,wc.issue_description,wc.status,wc.resolution,repl.serial_number,wc.created_at FROM warranty_claims wc JOIN inventory_serials ser ON ser.id=wc.serial_id LEFT JOIN inventory_serials repl ON repl.id=wc.replacement_serial_id WHERE wc.business_id=? AND (?='OWNER' OR EXISTS (SELECT 1 FROM business_membership_branches mb WHERE mb.business_id=wc.business_id AND mb.branch_id=wc.branch_id AND mb.user_id=?)) ORDER BY wc.created_at DESC LIMIT 100",
                (rs,n)->new WarrantyClaim(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),UUID.fromString(rs.getString(4)),rs.getString(5),rs.getString(6),rs.getString(7),rs.getString(8),rs.getTimestamp(9).toInstant()),businessId.toString(),role,userId.toString());
    }
    @Transactional
    public WarrantyClaim createWarrantyClaim(UUID userId, UUID businessId, OperationsController.WarrantyClaimRequest input) {
        SerialForClaim serial=jdbc.query("SELECT id,branch_id,sale_id,warranty_expires FROM inventory_serials WHERE business_id=? AND serial_number=? AND status='SOLD' FOR UPDATE",
                (rs,n)->new SerialForClaim(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),UUID.fromString(rs.getString(3)),rs.getDate(4)==null?null:rs.getDate(4).toLocalDate()),businessId.toString(),input.serialNumber().trim()).stream().findFirst().orElseThrow(()->notFound("Sold serial / IMEI not found"));
        requireBranch(userId,businessId,serial.branchId());
        if(serial.saleId()==null||serial.warrantyExpires()==null||serial.warrantyExpires().isBefore(java.time.LocalDate.now())) throw new ResponseStatusException(HttpStatus.CONFLICT,"This unit has no active warranty");
        UUID id=UUID.randomUUID(); Instant now=Instant.now();
        jdbc.update("INSERT INTO warranty_claims (id,business_id,branch_id,serial_id,sale_id,issue_description,status,created_by,updated_by,created_at,updated_at) VALUES (?,?,?,?,?,?,'OPEN',?,?,?,?)",id.toString(),businessId.toString(),serial.branchId().toString(),serial.id().toString(),serial.saleId().toString(),input.issue().trim(),userId.toString(),userId.toString(),Timestamp.from(now),Timestamp.from(now));
        return new WarrantyClaim(id,serial.branchId(),input.serialNumber().trim(),serial.saleId(),input.issue().trim(),"OPEN",null,null,now);
    }
    @Transactional
    public WarrantyClaim updateWarrantyClaim(UUID userId, UUID businessId, UUID claimId, OperationsController.WarrantyClaimUpdate input) {
        WarrantyClaim current=jdbc.query("SELECT wc.id,wc.branch_id,ser.serial_number,wc.sale_id,wc.issue_description,wc.status,wc.resolution,repl.serial_number,wc.created_at FROM warranty_claims wc JOIN inventory_serials ser ON ser.id=wc.serial_id LEFT JOIN inventory_serials repl ON repl.id=wc.replacement_serial_id WHERE wc.id=? AND wc.business_id=? FOR UPDATE",
                (rs,n)->new WarrantyClaim(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),UUID.fromString(rs.getString(4)),rs.getString(5),rs.getString(6),rs.getString(7),rs.getString(8),rs.getTimestamp(9).toInstant()),claimId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Warranty claim not found"));
        requireBranch(userId,businessId,current.branchId()); String next=input.status().trim().toUpperCase();
        boolean allowed="OPEN".equals(current.status())&&List.of("IN_REPAIR","RESOLVED","REPLACED","CANCELLED").contains(next)||"IN_REPAIR".equals(current.status())&&List.of("RESOLVED","REPLACED","CANCELLED").contains(next);
        if(!allowed) throw new ResponseStatusException(HttpStatus.CONFLICT,"This warranty claim cannot move from "+current.status()+" to "+next);
        String resolution=input.resolution()==null||input.resolution().isBlank()?null:input.resolution().trim();
        if(("RESOLVED".equals(next)||"REPLACED".equals(next))&&(resolution==null||resolution.isBlank())) throw badRequest("Record the repair or replacement outcome");
        String replacementId=null,replacementSerial=null;
        if("REPLACED".equals(next)){
            if(input.replacementSerialNumber()==null||input.replacementSerialNumber().isBlank())throw badRequest("Enter the replacement unit's serial / IMEI");
            ReplacementPair pair=jdbc.query("SELECT original.id,original.variant_id,original.warranty_expires,replacement.id,replacement.variant_id,replacement.branch_id,replacement.status FROM warranty_claims wc JOIN inventory_serials original ON original.id=wc.serial_id JOIN inventory_serials replacement ON replacement.business_id=wc.business_id AND replacement.serial_number=? WHERE wc.id=? AND wc.business_id=? FOR UPDATE",(rs,n)->new ReplacementPair(rs.getString(1),rs.getString(2),rs.getDate(3)==null?null:rs.getDate(3).toLocalDate(),rs.getString(4),rs.getString(5),rs.getString(6),rs.getString(7)),input.replacementSerialNumber().trim(),claimId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Replacement serial / IMEI not found in this business"));
            if(!"IN_STOCK".equals(pair.status())||!pair.originalVariantId().equals(pair.replacementVariantId())||!pair.replacementBranchId().equals(current.branchId().toString()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Replacement unit must be an in-stock unit of the same variant at the claim branch");
            if(jdbc.queryForObject("SELECT COUNT(*) FROM inventory_serials WHERE replaced_for_serial_id=?",Integer.class,pair.originalId())>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"This original unit already has a replacement");
            BigDecimal before=jdbc.query("SELECT quantity FROM branch_stock WHERE business_id=? AND branch_id=? AND variant_id=? FOR UPDATE",(rs,n)->rs.getBigDecimal(1),businessId.toString(),current.branchId().toString(),pair.originalVariantId()).stream().findFirst().orElse(BigDecimal.ZERO);
            if(before.compareTo(BigDecimal.ONE)<0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Replacement serial stock is inconsistent with the branch balance");
            BigDecimal after=before.subtract(BigDecimal.ONE);jdbc.update("UPDATE branch_stock SET quantity=? WHERE business_id=? AND branch_id=? AND variant_id=?",after,businessId.toString(),current.branchId().toString(),pair.originalVariantId());
            jdbc.update("UPDATE inventory_serials SET status='SOLD',sale_id=NULL,warranty_expires=?,replaced_for_serial_id=? WHERE id=? AND business_id=? AND status='IN_STOCK'",pair.warrantyExpires(),pair.originalId(),pair.replacementId(),businessId.toString());
            jdbc.update("INSERT INTO stock_movements(id,business_id,branch_id,variant_id,movement_type,quantity_delta,quantity_after,reason,created_by) VALUES(?,?,?,?,'WARRANTY_REPLACEMENT',?,?,?,?)",UUID.randomUUID().toString(),businessId.toString(),current.branchId().toString(),pair.originalVariantId(),BigDecimal.ONE.negate(),after,"Warranty replacement for serial "+current.serialNumber(),userId.toString());
            replacementId=pair.replacementId();replacementSerial=input.replacementSerialNumber().trim();
        }
        jdbc.update("UPDATE warranty_claims SET status=?,resolution=?,replacement_serial_id=?,updated_by=?,updated_at=CURRENT_TIMESTAMP(6) WHERE id=? AND business_id=?",next,resolution,replacementId,userId.toString(),claimId.toString(),businessId.toString());
        return new WarrantyClaim(current.id(),current.branchId(),current.serialNumber(),current.saleId(),current.issue(),next,resolution,replacementSerial,current.createdAt());
    }
    private void requireMember(UUID user,UUID business) { if(jdbc.queryForObject("SELECT COUNT(*) FROM business_memberships WHERE user_id=? AND business_id=?",Integer.class,user.toString(),business.toString())==0) throw notFound("Business not found"); }
    private void requireBranch(UUID user,UUID business,UUID branch) {
        requireMember(user,business);
        String role=jdbc.queryForObject("SELECT role FROM business_memberships WHERE user_id=? AND business_id=?",String.class,user.toString(),business.toString());
        int count="OWNER".equals(role)?jdbc.queryForObject("SELECT COUNT(*) FROM business_branches WHERE id=? AND business_id=?",Integer.class,branch.toString(),business.toString()):jdbc.queryForObject("SELECT COUNT(*) FROM business_membership_branches WHERE user_id=? AND business_id=? AND branch_id=?",Integer.class,user.toString(),business.toString(),branch.toString());
        if(count==0) throw notFound("Branch not found");
    }
    private void requireCustomer(UUID business,UUID customer) { if(jdbc.queryForObject("SELECT COUNT(*) FROM customers WHERE id=? AND business_id=?",Integer.class,customer.toString(),business.toString())==0) throw notFound("Customer not found"); }
    private String roleFor(UUID user,UUID business) { return jdbc.queryForObject("SELECT role FROM business_memberships WHERE user_id=? AND business_id=?",String.class,user.toString(),business.toString()); }
    private void fulfillOrder(UUID userId,UUID businessId,CustomerOrder order,boolean reservedOnlineOrder) {
        List<OrderItem> items=jdbc.query("SELECT oi.variant_id,oi.quantity,oi.unit_price,v.batch_tracked,v.serial_tracked FROM customer_order_items oi JOIN inventory_variants v ON v.id=oi.variant_id AND v.business_id=oi.business_id WHERE oi.order_id=? AND oi.business_id=? FOR UPDATE",
                (rs,n)->new OrderItem(UUID.fromString(rs.getString(1)),rs.getBigDecimal(2),rs.getBigDecimal(3),rs.getBoolean(4),rs.getBoolean(5)),order.id().toString(),businessId.toString());
        for(OrderItem item:items) {
            if(item.batchTracked()||item.serialTracked()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Tracked batch/serial orders must be fulfilled through POS checkout");
            if(reservedOnlineOrder) continue;
            BigDecimal stock=jdbc.query("SELECT quantity FROM branch_stock WHERE business_id=? AND branch_id=? AND variant_id=? FOR UPDATE",(rs,n)->rs.getBigDecimal(1),businessId.toString(),order.branchId().toString(),item.variantId().toString()).stream().findFirst().orElse(BigDecimal.ZERO);
            if(stock.compareTo(item.quantity())<0) throw new ResponseStatusException(HttpStatus.CONFLICT,"Not enough stock to complete this order");
            BigDecimal after=stock.subtract(item.quantity());
            jdbc.update("UPDATE branch_stock SET quantity=? WHERE business_id=? AND branch_id=? AND variant_id=?",after,businessId.toString(),order.branchId().toString(),item.variantId().toString());
            jdbc.update("INSERT INTO stock_movements (id,business_id,branch_id,variant_id,movement_type,quantity_delta,quantity_after,reason,supplier_id,created_by,created_at) VALUES (?,?,?,?,'SALE',?,?,?,NULL,?,?)",UUID.randomUUID().toString(),businessId.toString(),order.branchId().toString(),item.variantId().toString(),item.quantity().negate(),after,"Customer order "+order.orderNumber(),userId.toString(),Timestamp.from(Instant.now()));
        }
    }
    private void releaseOnlineOrder(UUID userId,UUID businessId,CustomerOrder order) {
        List<OrderItem> items=jdbc.query("SELECT oi.variant_id,oi.quantity,oi.unit_price,v.batch_tracked,v.serial_tracked FROM customer_order_items oi JOIN inventory_variants v ON v.id=oi.variant_id AND v.business_id=oi.business_id WHERE oi.order_id=? AND oi.business_id=? FOR UPDATE",
                (rs,n)->new OrderItem(UUID.fromString(rs.getString(1)),rs.getBigDecimal(2),rs.getBigDecimal(3),rs.getBoolean(4),rs.getBoolean(5)),order.id().toString(),businessId.toString());
        for(OrderItem item:items) {
            BigDecimal after=jdbc.query("SELECT quantity FROM branch_stock WHERE business_id=? AND branch_id=? AND variant_id=? FOR UPDATE",(rs,n)->rs.getBigDecimal(1),businessId.toString(),order.branchId().toString(),item.variantId().toString()).stream().findFirst().orElseThrow(()->notFound("Reserved stock was not found" )).add(item.quantity());
            jdbc.update("UPDATE branch_stock SET quantity=? WHERE business_id=? AND branch_id=? AND variant_id=?",after,businessId.toString(),order.branchId().toString(),item.variantId().toString());
            jdbc.update("INSERT INTO stock_movements(id,business_id,branch_id,variant_id,movement_type,quantity_delta,quantity_after,reason,created_by) VALUES(?,?,?,?,'ONLINE_CANCEL',?,?,?,?)",UUID.randomUUID().toString(),businessId.toString(),order.branchId().toString(),item.variantId().toString(),item.quantity(),after,"Cancelled online order "+order.orderNumber(),userId.toString());
        }
    }
    private String blankToNull(String value) { return value==null||value.isBlank()?null:value.trim(); }
    private ResponseStatusException notFound(String text) { return new ResponseStatusException(HttpStatus.NOT_FOUND,text); }
    private ResponseStatusException badRequest(String text) { return new ResponseStatusException(HttpStatus.BAD_REQUEST,text); }

    public record Customer(UUID id,String name,String email,String phone,Instant createdAt) {}
    public record CustomerOrder(UUID id,UUID branchId,UUID customerId,String orderNumber,String status,BigDecimal total,BigDecimal paidTotal,Instant createdAt,UUID fulfilledSaleId,String deliveryMethod,String deliveryAddress) {
        public CustomerOrder(UUID id,UUID branchId,UUID customerId,String orderNumber,String status,BigDecimal total,BigDecimal paidTotal,Instant createdAt,UUID fulfilledSaleId){this(id,branchId,customerId,orderNumber,status,total,paidTotal,createdAt,fulfilledSaleId,"PICKUP",null);}
    }
    public record OrderFulfillmentLine(UUID variantId,String productName,String variantName,String sku,BigDecimal quantity,boolean serialTracked,boolean batchTracked){}
    public record Payment(UUID id,UUID branchId,String type,String method,BigDecimal amount,UUID referenceId,Instant createdAt) {}
    public record PurchaseOrder(UUID id,UUID branchId,UUID supplierId,String orderNumber,String status,BigDecimal total,BigDecimal receivedTotal,BigDecimal returnedTotal,BigDecimal paidTotal,BigDecimal balanceDue,BigDecimal supplierCredit,Instant createdAt,List<PurchaseLineSummary> lines) {
        public PurchaseOrder(UUID id,UUID branchId,UUID supplierId,String orderNumber,String status,BigDecimal total,Instant createdAt,List<PurchaseLineSummary> lines){this(id,branchId,supplierId,orderNumber,status,total,lines.stream().map(line->line.receivedQuantity().multiply(line.unitCost())).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2,java.math.RoundingMode.HALF_UP),BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,createdAt,lines);}
    }
    public record PurchaseLineSummary(UUID id,UUID variantId,BigDecimal quantity,BigDecimal receivedQuantity,BigDecimal returnedQuantity,BigDecimal unitCost) {}
    public record SaleReturn(UUID id,UUID saleId,BigDecimal refundTotal,Instant createdAt) {}
    public record OrderReturn(UUID id,UUID orderId,BigDecimal refundTotal,String orderStatus,Instant createdAt) {}
    public record WarrantyClaim(UUID id,UUID branchId,String serialNumber,UUID saleId,String issue,String status,String resolution,String replacementSerialNumber,Instant createdAt) {}
    private record SaleBranch(UUID branchId,BigDecimal total,String paymentMethod) {}
    private record SerialForClaim(UUID id,UUID branchId,UUID saleId,java.time.LocalDate warrantyExpires) {}
    private record ReplacementPair(String originalId,String originalVariantId,java.time.LocalDate warrantyExpires,String replacementId,String replacementVariantId,String replacementBranchId,String status){}
    private record PurchaseHeader(UUID branchId,UUID supplierId,String number,String status,BigDecimal total,Instant createdAt) {}
    private record CreditPurchaseHeader(UUID id,UUID branchId,UUID supplierId,String number,String status,BigDecimal paidTotal) {}
    private record PurchaseSnapshot(UUID branchId,UUID supplierId,String number,String status,BigDecimal total,BigDecimal paidTotal,Instant createdAt){}
    private record PurchaseItem(UUID variantId,BigDecimal ordered,BigDecimal received,boolean batchTracked,boolean serialTracked) {}
    private record SupplierReturnLine(UUID variantId,BigDecimal received,BigDecimal returned,BigDecimal unitCost,boolean batchTracked,boolean serialTracked) {}
    private record PreparedSupplierReturn(UUID purchaseOrderItemId,UUID variantId,BigDecimal quantity,BigDecimal unitCost,BigDecimal creditAmount,String batchNumber,String batchTraceId,List<String> serialIds,boolean batchTracked,boolean serialTracked) {}
    private record OrderReturnLine(UUID itemId,UUID variantId,BigDecimal quantity,BigDecimal unitPrice,BigDecimal lineTotal,boolean batchTracked,boolean serialTracked,BigDecimal returnQuantity,BigDecimal refundAmount) {
        private OrderReturnLine withReturn(BigDecimal qty,BigDecimal amount){return new OrderReturnLine(itemId,variantId,quantity,unitPrice,lineTotal,batchTracked,serialTracked,qty,amount);}
    }
    private record OrderItem(UUID variantId,BigDecimal quantity,BigDecimal price,boolean batchTracked,boolean serialTracked) {}
    private static final class ReturnDetail {
        private final UUID variantId; private final BigDecimal soldQuantity; private final BigDecimal lineTotal; private final boolean batchTracked; private final boolean serialTracked; private final UUID saleItemId; private final BigDecimal quantity;
        private final List<BatchRestore> batchRestores; private final List<String> serials; private BigDecimal amount;
        private ReturnDetail(UUID variantId,BigDecimal soldQuantity,BigDecimal lineTotal,boolean batchTracked,boolean serialTracked,UUID saleItemId,BigDecimal quantity,List<BatchRestore> batchRestores,List<String> serials) { this.variantId=variantId;this.soldQuantity=soldQuantity;this.lineTotal=lineTotal;this.batchTracked=batchTracked;this.serialTracked=serialTracked;this.saleItemId=saleItemId;this.quantity=quantity;this.batchRestores=batchRestores;this.serials=serials; }
        private UUID variantId(){return variantId;} private BigDecimal soldQuantity(){return soldQuantity;} private BigDecimal lineTotal(){return lineTotal;} private boolean batchTracked(){return batchTracked;} private boolean serialTracked(){return serialTracked;} private UUID saleItemId(){return saleItemId;} private List<BatchRestore> batchRestores(){return batchRestores;} private List<String> serials(){return serials;} private BigDecimal amount(){return amount;} private void setAmount(BigDecimal amount){this.amount=amount;} private BigDecimal quantity(){return quantity;}
    }
    private record BatchRestore(UUID id,String batchNumber,BigDecimal quantity) {}
}
