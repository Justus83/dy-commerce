package com.dycommerce.sales;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.dycommerce.notifications.BusinessNotificationService;
import com.dycommerce.notifications.CustomerOrderNotificationService;
import com.dycommerce.audit.BusinessActivityService;
import com.dycommerce.business.BusinessPermissionService;

@Service
public class SalesService {
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private final JdbcTemplate jdbc;
    private final BusinessNotificationService notifications;
    private final CustomerOrderNotificationService customerNotifications;
    private final BusinessActivityService activity;
    private final BusinessPermissionService permissions;

    public SalesService(JdbcTemplate jdbc,BusinessNotificationService notifications,CustomerOrderNotificationService customerNotifications,BusinessActivityService activity,BusinessPermissionService permissions) { this.jdbc = jdbc;this.notifications=notifications;this.customerNotifications=customerNotifications;this.activity=activity;this.permissions=permissions; }

    @Transactional
    public Receipt completeSale(UUID userId, UUID businessId, SaleRequest request) {
        String role = roleFor(userId, businessId);
        permissions.require(userId,businessId,"CREATE_SALES");
        requireBranchAccess(userId, businessId, request.branchId(), role);
        OrderSale orderSale=request.customerOrderId()==null?null:jdbc.query("SELECT id,branch_id,status,subtotal,discount_percent,discount_amount,tax_rate,tax_amount,shipping_fee,total,paid_total,storefront_token IS NOT NULL FROM customer_orders WHERE id=? AND business_id=? FOR UPDATE",(rs,n)->new OrderSale(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getBigDecimal(4),rs.getBigDecimal(5),rs.getBigDecimal(6),rs.getBigDecimal(7),rs.getBigDecimal(8),rs.getBigDecimal(9),rs.getBigDecimal(10),rs.getBigDecimal(11),rs.getBoolean(12)),request.customerOrderId().toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Customer order not found"));
        if(orderSale!=null){
            if(!orderSale.branchId().equals(request.branchId()))throw badRequest("Fulfill the order at its assigned branch");
            if(!"PROCESSING".equals(orderSale.status()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Start processing this order before POS fulfillment");
            if(orderSale.paidTotal().compareTo(orderSale.total())<0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Collect the remaining order payment before POS fulfillment");
            if(request.tabId()!=null||request.tableId()!=null)throw badRequest("Customer orders do not use restaurant table checkout");
        }
        List<SaleLineRequest> requestedLines=request.lines()==null?List.of():request.lines();
        if(request.tabId()!=null){
            if(!"RESTAURANT".equals(jdbc.queryForObject("SELECT business_type FROM businesses WHERE id=?",String.class,businessId.toString())))throw badRequest("Table tabs require a restaurant business");
            String table=jdbc.query("SELECT table_id FROM restaurant_tabs WHERE id=? AND business_id=? AND branch_id=? AND status='OPEN' FOR UPDATE",(rs,n)->rs.getString(1),request.tabId().toString(),businessId.toString(),request.branchId().toString()).stream().findFirst().orElseThrow(()->notFound("Open table tab not found"));
            if(request.tableId()==null||!table.equals(request.tableId().toString()))throw badRequest("The selected table does not match this open tab");
            if(jdbc.queryForObject("SELECT COUNT(*) FROM restaurant_tab_items WHERE tab_id=? AND sent_at IS NULL",Integer.class,request.tabId().toString())>0)throw badRequest("Send all new table items to the kitchen before checkout");
            requestedLines=jdbc.query("SELECT variant_id,SUM(quantity) FROM restaurant_tab_items WHERE tab_id=? GROUP BY variant_id",(rs,n)->new SaleLineRequest(UUID.fromString(rs.getString(1)),rs.getBigDecimal(2),List.of()),request.tabId().toString());
        }
        if ((requestedLines == null || requestedLines.isEmpty())&&orderSale==null) throw badRequest("Add at least one product to the cart");
        BigDecimal discountPercent=orderSale==null?request.discountPercent():orderSale.discountPercent();
        if (discountPercent == null || discountPercent.signum() < 0 || discountPercent.compareTo(HUNDRED) > 0)
            throw badRequest("Discount must be between 0 and 100 percent");
        if (orderSale==null&&discountPercent.signum() > 0) permissions.require(userId,businessId,"APPLY_DISCOUNTS");
        String saleTender=orderSale==null?(request.paymentMethod()==null||request.paymentMethod().isBlank()?"CASH":request.paymentMethod().trim().toUpperCase(Locale.ROOT)):"ORDER";
        if(orderSale==null){
            if(!List.of("CASH","CARD","DIGITAL").contains(saleTender))throw badRequest("Choose cash, card, or digital payment");
            String setting=switch(saleTender){case "CASH"->"accept_cash";case "CARD"->"accept_card";default->"accept_digital";};
            Boolean enabled=jdbc.queryForObject("SELECT "+setting+" FROM businesses WHERE id=?",Boolean.class,businessId.toString());
            if(!Boolean.TRUE.equals(enabled))throw new ResponseStatusException(HttpStatus.CONFLICT,saleTender+" payments are disabled for this business");
        }
        BigDecimal taxRate = orderSale==null?jdbc.queryForObject("SELECT tax_rate FROM businesses WHERE id = ?", BigDecimal.class, businessId.toString()):orderSale.taxRate();
        String businessType = jdbc.queryForObject("SELECT business_type FROM businesses WHERE id = ?", String.class, businessId.toString());
        if (orderSale==null&&"RESTAURANT".equals(businessType) && request.tableId() == null) throw badRequest("Select a restaurant table before checkout");
        if (!"RESTAURANT".equals(businessType) && request.tableId() != null) throw badRequest("Tables are only used by restaurant businesses");
        if (request.tableId() != null && jdbc.queryForObject("SELECT COUNT(*) FROM restaurant_tables WHERE id = ? AND business_id = ? AND branch_id = ? AND active = TRUE", Integer.class,
                request.tableId().toString(), businessId.toString(), request.branchId().toString()) == 0) throw notFound("Restaurant table not found at this branch");

        Set<UUID> seenVariants = new HashSet<>();
        List<CalculatedLine> calculated = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal discountTotal = BigDecimal.ZERO;
        BigDecimal taxTotal = BigDecimal.ZERO;
        java.util.Map<UUID,OrderSaleLine> orderSaleLines=new java.util.HashMap<>();
        if(orderSale!=null){for(OrderSaleLine saved:jdbc.query("SELECT variant_id,quantity,unit_price,discount_amount,tax_amount,line_total FROM customer_order_items WHERE order_id=? AND business_id=? FOR UPDATE",(rs,n)->new OrderSaleLine(UUID.fromString(rs.getString(1)),rs.getBigDecimal(2),rs.getBigDecimal(3),rs.getBigDecimal(4),rs.getBigDecimal(5),rs.getBigDecimal(6)),request.customerOrderId().toString(),businessId.toString()))if(orderSaleLines.put(saved.variantId(),saved)!=null)throw new ResponseStatusException(HttpStatus.CONFLICT,"This order has duplicate product lines; it must be consolidated before POS fulfillment");
            java.util.Map<UUID,List<String>> serialInputs=new java.util.HashMap<>();for(SaleLineRequest input:requestedLines)if(input.variantId()==null||serialInputs.put(input.variantId(),input.serialNumbers()==null?List.of():input.serialNumbers())!=null)throw badRequest("List serial numbers once per order product");
            if(!orderSaleLines.keySet().containsAll(serialInputs.keySet()))throw badRequest("Serial number entry contains a product that is not in this order");
            requestedLines=orderSaleLines.values().stream().map(saved->new SaleLineRequest(saved.variantId(),saved.quantity(),serialInputs.getOrDefault(saved.variantId(),List.of()))).toList();}
        for (SaleLineRequest line : requestedLines) {
            if (line.variantId() == null || line.quantity() == null || line.quantity().signum() <= 0)
                throw badRequest("Each product must have a variant and a positive quantity");
            if (!seenVariants.add(line.variantId())) throw badRequest("Each product variant should appear once in the cart");
            VariantForSale variant = jdbc.query("""
                    SELECT v.id, v.sku, v.name variant_name, v.selling_price, p.name product_name,
                           v.batch_tracked, v.serial_tracked, v.warranty_months
                    FROM inventory_variants v JOIN inventory_products p ON p.id = v.product_id AND p.business_id = v.business_id
                    WHERE v.id = ? AND v.business_id = ? AND p.active = TRUE
                    """, (rs, n) -> new VariantForSale(UUID.fromString(rs.getString("id")), rs.getString("sku"), rs.getString("variant_name"), rs.getBigDecimal("selling_price"), rs.getString("product_name"), rs.getBoolean("batch_tracked"), rs.getBoolean("serial_tracked"), rs.getInt("warranty_months")),
                    line.variantId().toString(), businessId.toString()).stream().findFirst().orElseThrow(() -> notFound("A product in this cart is no longer available"));
            OrderSaleLine savedOrderLine=orderSale==null?null:orderSaleLines.get(line.variantId());
            if(orderSale!=null&&(savedOrderLine==null||savedOrderLine.quantity().compareTo(line.quantity())!=0))throw new ResponseStatusException(HttpStatus.CONFLICT,"Order lines changed during POS fulfillment");
            BigDecimal available = jdbc.query("SELECT quantity FROM branch_stock WHERE business_id = ? AND branch_id = ? AND variant_id = ? FOR UPDATE",
                    (rs, n) -> rs.getBigDecimal(1), businessId.toString(), request.branchId().toString(), variant.id().toString()).stream().findFirst().orElse(BigDecimal.ZERO);
            if(request.tabId()!=null||orderSale!=null&&orderSale.reservedOnlineOrder())available=available.add(line.quantity());
            if (available.compareTo(line.quantity()) < 0)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Not enough stock for " + variant.sku() + ". Available: " + available.stripTrailingZeros().toPlainString());
            List<BatchUse> batchUses = variant.batchTracked() ? lockAvailableBatches(businessId, request.branchId(), variant.id(), line.quantity(), variant.sku()) : List.of();
            List<String> serials = variant.serialTracked() ? validateSerials(businessId, request.branchId(), variant, line) : List.of();
            BigDecimal unitPrice=savedOrderLine==null?variant.sellingPrice():savedOrderLine.unitPrice();
            BigDecimal gross = unitPrice.multiply(line.quantity()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineDiscount = savedOrderLine==null?gross.multiply(discountPercent).divide(HUNDRED, 2, RoundingMode.HALF_UP):savedOrderLine.discountAmount();
            BigDecimal lineTax = savedOrderLine==null?gross.subtract(lineDiscount).multiply(taxRate).divide(HUNDRED, 2, RoundingMode.HALF_UP):savedOrderLine.taxAmount();
            BigDecimal lineTotal = savedOrderLine==null?gross.subtract(lineDiscount).add(lineTax):savedOrderLine.lineTotal();
            calculated.add(new CalculatedLine(variant,line.quantity(),available,unitPrice,gross,lineDiscount,lineTax,lineTotal,batchUses,serials));
            subtotal = subtotal.add(gross);
            discountTotal = discountTotal.add(lineDiscount);
            taxTotal = taxTotal.add(lineTax);
        }
        if(orderSale!=null&&seenVariants.size()!=orderSaleLines.size())throw new ResponseStatusException(HttpStatus.CONFLICT,"Order product lines changed during POS fulfillment");
        BigDecimal shippingFee=orderSale==null?BigDecimal.ZERO:orderSale.shippingFee();
        if(orderSale!=null){subtotal=orderSale.subtotal();discountTotal=orderSale.discountAmount();taxTotal=orderSale.taxAmount();}
        BigDecimal total = subtotal.subtract(discountTotal).add(taxTotal).add(shippingFee).setScale(2, RoundingMode.HALF_UP);
        if(orderSale!=null&&total.compareTo(orderSale.total())!=0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Stored order totals no longer reconcile; review the order before fulfillment");
        BigDecimal amountTendered=orderSale==null?("CASH".equals(saleTender)?request.amountTendered():total):total;
        if (amountTendered == null || amountTendered.compareTo(total) < 0) throw badRequest("Cash received is less than the sale total");
        if(orderSale==null&& !"CASH".equals(saleTender)&&amountTendered.compareTo(total)!=0)throw badRequest("Card and digital tender must match the sale total");
        BigDecimal changeDue = orderSale==null&&"CASH".equals(saleTender)?amountTendered.subtract(total).setScale(2, RoundingMode.HALF_UP):BigDecimal.ZERO;

        UUID saleId = UUID.randomUUID();
        String receiptNo = "DY-" + Instant.now().toEpochMilli() + "-" + saleId.toString().substring(0, 6).toUpperCase(Locale.ROOT);
        Instant now = Instant.now();
        String paymentMethod=saleTender;
        jdbc.update("INSERT INTO sales (id,business_id,branch_id,receipt_number,subtotal,discount_percent,discount_amount,tax_rate,tax_amount,total,shipping_fee,payment_method,amount_tendered,change_due,sold_by,created_at,table_id,customer_order_id) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                saleId.toString(),businessId.toString(),request.branchId().toString(),receiptNo,subtotal,discountPercent,discountTotal,taxRate,taxTotal,total,shippingFee,paymentMethod,amountTendered,changeDue,userId.toString(),Timestamp.from(now),request.tableId()==null?null:request.tableId().toString(),request.customerOrderId()==null?null:request.customerOrderId().toString());
        if(orderSale==null)jdbc.update("INSERT INTO business_payments (id,business_id,branch_id,payment_type,payment_method,amount,reference_id,recorded_by,external_reference,created_at) VALUES (?,?,?,'SALE',?,?,?,?,?,?)",
                UUID.randomUUID().toString(), businessId.toString(), request.branchId().toString(), saleTender, total, saleId.toString(), userId.toString(),request.paymentReference()==null||request.paymentReference().isBlank()?null:request.paymentReference().trim(), Timestamp.from(now));
        if (request.tableId() != null && request.tabId()==null) jdbc.update("INSERT INTO kitchen_tickets (id, business_id, branch_id, sale_id, table_id, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, 'PENDING', ?, ?)",
                UUID.randomUUID().toString(), businessId.toString(), request.branchId().toString(), saleId.toString(), request.tableId().toString(), Timestamp.from(now), Timestamp.from(now));
        if(request.tabId()!=null)jdbc.update("UPDATE restaurant_tabs SET status='PAID',closed_sale_id=?,closed_at=? WHERE id=? AND business_id=? AND status='OPEN'",saleId.toString(),Timestamp.from(now),request.tabId().toString(),businessId.toString());

        List<ReceiptLine> receiptLines = new ArrayList<>();
        for (CalculatedLine line : calculated) {
            VariantForSale variant = line.variant();
            BigDecimal newStock = line.available().subtract(line.quantity());
            jdbc.update("UPDATE branch_stock SET quantity = ? WHERE business_id = ? AND branch_id = ? AND variant_id = ?",
                    newStock, businessId.toString(), request.branchId().toString(), variant.id().toString());
            UUID itemId = UUID.randomUUID();
            String itemName = variant.productName() + ("Standard".equals(variant.variantName()) ? "" : " — " + variant.variantName());
            jdbc.update("""
                    INSERT INTO sale_items (id, sale_id, business_id, variant_id, sku, product_name, quantity, unit_price, discount_amount, tax_amount, line_total)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, itemId.toString(), saleId.toString(), businessId.toString(), variant.id().toString(), variant.sku(), itemName,
                    line.quantity(),line.unitPrice(),line.discount(),line.tax(),line.total());
            jdbc.update("""
                    INSERT INTO stock_movements (id, business_id, branch_id, variant_id, movement_type, quantity_delta,
                        quantity_after, reason, supplier_id, created_by, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, ?)
                    """, UUID.randomUUID().toString(), businessId.toString(), request.branchId().toString(), variant.id().toString(),
                    request.tabId()!=null?"TABLE_SETTLED":orderSale!=null&&orderSale.reservedOnlineOrder()?"ORDER_FULFILLMENT":"SALE",request.tabId()!=null||orderSale!=null&&orderSale.reservedOnlineOrder()?BigDecimal.ZERO:line.quantity().negate(),newStock,(request.tabId()==null?"POS sale ":"Settled restaurant tab ")+receiptNo,userId.toString(),Timestamp.from(now));
            for (BatchUse batch : line.batches()) jdbc.update("UPDATE inventory_batches SET quantity = quantity - ? WHERE business_id = ? AND branch_id = ? AND variant_id = ? AND batch_number = ?",
                    batch.quantity(), businessId.toString(), request.branchId().toString(), variant.id().toString(), batch.batchNumber());
            List<BatchAllocation> batchAllocations = new ArrayList<>();
            for (BatchUse batch : line.batches()) {
                jdbc.update("INSERT INTO sale_item_batch_allocations (id,business_id,sale_item_id,branch_id,variant_id,batch_number,quantity) VALUES (?,?,?,?,?,?,?)",
                        UUID.randomUUID().toString(), businessId.toString(), itemId.toString(), request.branchId().toString(), variant.id().toString(), batch.batchNumber(), batch.quantity());
                batchAllocations.add(new BatchAllocation(batch.batchNumber(), batch.quantity()));
            }
            for (String serial : line.serials()) jdbc.update("INSERT INTO sale_item_serial_allocations (business_id,sale_item_id,serial_number) VALUES (?,?,?)",
                    businessId.toString(), itemId.toString(), serial);
            for (String serial : line.serials()) jdbc.update("UPDATE inventory_serials SET status = 'SOLD', sale_id = ?, warranty_expires = DATE_ADD(CURRENT_DATE, INTERVAL warranty_months MONTH) WHERE business_id = ? AND branch_id = ? AND variant_id = ? AND serial_number = ? AND status = 'IN_STOCK'",
                    saleId.toString(), businessId.toString(), request.branchId().toString(), variant.id().toString(), serial);
            receiptLines.add(new ReceiptLine(itemId,itemName,variant.variantName(),variant.sku(),line.quantity(),line.unitPrice(),line.discount(),line.tax(),line.total(),line.serials(),batchAllocations));
        }
        if(orderSale!=null){int linked=jdbc.update("UPDATE customer_orders SET status='COMPLETED' WHERE id=? AND business_id=? AND status='PROCESSING' AND paid_total>=total",request.customerOrderId().toString(),businessId.toString());if(linked!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"Order payment or status changed before fulfillment");customerNotifications.publish(businessId,request.customerOrderId(),"Your order is complete","The business has completed your order.");}
        activity.record(businessId,userId,"SALE_COMPLETED","SALE",saleId,"Sale "+receiptNo+" completed for "+total.toPlainString());
        notifications.publish(businessId,request.branchId(),"STAFF","SALE_COMPLETED","Sale completed","Receipt "+receiptNo+" · "+total.toPlainString(),saleId);
        return new Receipt(saleId,businessId,request.branchId(),receiptNo,subtotal,discountPercent,discountTotal,taxRate,taxTotal,shippingFee,total,paymentMethod,amountTendered,changeDue,null,now,receiptLines);
    }

    public Receipt getReceipt(UUID userId, UUID businessId, UUID saleId) {
        String role = roleFor(userId, businessId);
        Header header = jdbc.query("""
                SELECT id, branch_id, receipt_number, subtotal, discount_percent, discount_amount, tax_rate, tax_amount,
                       shipping_fee,total, payment_method, amount_tendered, change_due, sold_by, created_at
                FROM sales WHERE id = ? AND business_id = ?
                """, (rs, n) -> new Header(UUID.fromString(rs.getString("id")), UUID.fromString(rs.getString("branch_id")), rs.getString("receipt_number"),
                rs.getBigDecimal("subtotal"), rs.getBigDecimal("discount_percent"), rs.getBigDecimal("discount_amount"), rs.getBigDecimal("tax_rate"),
                rs.getBigDecimal("tax_amount"),rs.getBigDecimal("shipping_fee"), rs.getBigDecimal("total"), rs.getString("payment_method"), rs.getBigDecimal("amount_tendered"),
                rs.getBigDecimal("change_due"), UUID.fromString(rs.getString("sold_by")), rs.getTimestamp("created_at").toInstant()), saleId.toString(), businessId.toString())
                .stream().findFirst().orElseThrow(() -> notFound("Receipt not found"));
        requireBranchAccess(userId, businessId, header.branchId(), role);
        String seller = jdbc.queryForObject("SELECT full_name FROM app_users WHERE id = ?", String.class, header.soldBy().toString());
        List<ReceiptLine> lines = jdbc.query("SELECT id, product_name, sku, quantity, unit_price, discount_amount, tax_amount, line_total FROM sale_items WHERE sale_id = ? ORDER BY id",
                (rs, n) -> {
                    UUID itemId = UUID.fromString(rs.getString("id"));
                    List<String> serials = jdbc.query("SELECT serial_number FROM sale_item_serial_allocations WHERE sale_item_id=? ORDER BY serial_number", (serialRs, serialN) -> serialRs.getString(1), itemId.toString());
                    List<BatchAllocation> batches = jdbc.query("SELECT batch_number,quantity FROM sale_item_batch_allocations WHERE sale_item_id=? ORDER BY batch_number", (batchRs, batchN) -> new BatchAllocation(batchRs.getString(1), batchRs.getBigDecimal(2)), itemId.toString());
                    return new ReceiptLine(itemId, rs.getString("product_name"), "", rs.getString("sku"), rs.getBigDecimal("quantity"), rs.getBigDecimal("unit_price"), rs.getBigDecimal("discount_amount"), rs.getBigDecimal("tax_amount"), rs.getBigDecimal("line_total"), serials, batches);
                }, saleId.toString());
        return new Receipt(header.id(),businessId,header.branchId(),header.receiptNumber(),header.subtotal(),header.discountPercent(),header.discountAmount(),header.taxRate(),header.taxAmount(),header.shippingFee(),header.total(),header.paymentMethod(),header.amountTendered(),header.changeDue(),seller,header.createdAt(),lines);
    }

    public List<SaleSummary> recentSales(UUID userId, UUID businessId) {
        String role=roleFor(userId,businessId);
        return jdbc.query("SELECT s.id,s.branch_id,s.receipt_number,s.total,s.created_at FROM sales s WHERE s.business_id=? AND (?='OWNER' OR EXISTS (SELECT 1 FROM business_membership_branches mb WHERE mb.business_id=s.business_id AND mb.branch_id=s.branch_id AND mb.user_id=?)) ORDER BY s.created_at DESC LIMIT 50",
                (rs,n)->new SaleSummary(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getBigDecimal(4),rs.getTimestamp(5).toInstant()),businessId.toString(),role,userId.toString());
    }

    private List<BatchUse> lockAvailableBatches(UUID businessId, UUID branchId, UUID variantId, BigDecimal quantity, String sku) {
        List<BatchRow> batches = jdbc.query("SELECT ib.batch_number, ib.expiry_date, ib.quantity FROM inventory_batches ib WHERE ib.business_id = ? AND ib.branch_id = ? AND ib.variant_id = ? AND ib.expiry_date >= CURRENT_DATE AND ib.quantity > 0 AND NOT EXISTS (SELECT 1 FROM inventory_recalls r WHERE r.business_id=ib.business_id AND r.variant_id=ib.variant_id AND r.tracking_type='BATCH' AND r.tracking_code=ib.batch_number AND r.status='ACTIVE' AND (r.branch_id IS NULL OR r.branch_id=ib.branch_id)) ORDER BY ib.expiry_date FOR UPDATE",
                (rs, n) -> new BatchRow(rs.getString(1), rs.getDate(2).toLocalDate(), rs.getBigDecimal(3)), businessId.toString(), branchId.toString(), variantId.toString());
        BigDecimal remaining = quantity;
        List<BatchUse> uses = new ArrayList<>();
        for (BatchRow batch : batches) {
            if (remaining.signum() == 0) break;
            BigDecimal take = remaining.min(batch.quantity());
            uses.add(new BatchUse(batch.number(), take));
            remaining = remaining.subtract(take);
        }
        if (remaining.signum() > 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Not enough unexpired batch stock for " + sku);
        return uses;
    }

    private List<String> validateSerials(UUID businessId, UUID branchId, VariantForSale variant, SaleLineRequest line) {
        if (line.quantity().stripTrailingZeros().scale() > 0 || line.quantity().intValue() != (line.serialNumbers() == null ? 0 : line.serialNumbers().size()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter one serial/IMEI number for each unit of " + variant.sku());
        Set<String> unique = new HashSet<>();
        for (String serial : line.serialNumbers()) {
            if (serial == null || serial.isBlank() || !unique.add(serial.trim())) throw badRequest("Serial/IMEI numbers must be present and unique");
            List<String> found = jdbc.query("SELECT s.id FROM inventory_serials s WHERE s.business_id = ? AND s.branch_id = ? AND s.variant_id = ? AND s.serial_number = ? AND s.status = 'IN_STOCK' AND NOT EXISTS (SELECT 1 FROM inventory_recalls r WHERE r.business_id=s.business_id AND r.variant_id=s.variant_id AND r.tracking_type='SERIAL' AND r.tracking_code=s.serial_number AND r.status='ACTIVE' AND (r.branch_id IS NULL OR r.branch_id=s.branch_id)) FOR UPDATE",
                    (rs, n) -> rs.getString(1), businessId.toString(), branchId.toString(), variant.id().toString(), serial.trim());
            if (found.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Serial/IMEI " + serial + " is not available at this branch");
        }
        return unique.stream().toList();
    }

    private String roleFor(UUID userId, UUID businessId) {
        return jdbc.query("SELECT role FROM business_memberships WHERE business_id = ? AND user_id = ?", (rs, n) -> rs.getString(1), businessId.toString(), userId.toString())
                .stream().findFirst().orElseThrow(() -> notFound("Business not found"));
    }

    private void requireBranchAccess(UUID userId, UUID businessId, UUID branchId, String role) {
        int count = "OWNER".equals(role)
                ? jdbc.queryForObject("SELECT COUNT(*) FROM business_branches WHERE business_id = ? AND id = ?", Integer.class, businessId.toString(), branchId.toString())
                : jdbc.queryForObject("SELECT COUNT(*) FROM business_membership_branches WHERE business_id = ? AND branch_id = ? AND user_id = ?", Integer.class, businessId.toString(), branchId.toString(), userId.toString());
        if (count == 0) throw notFound("Branch not found");
    }

    private ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
    private ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException forbidden(String message) { return new ResponseStatusException(HttpStatus.FORBIDDEN, message); }

    private record VariantForSale(UUID id, String sku, String variantName, BigDecimal sellingPrice, String productName, boolean batchTracked, boolean serialTracked, int warrantyMonths) {}
    private record BatchRow(String number, LocalDate expiryDate, BigDecimal quantity) {}
    private record BatchUse(String batchNumber, BigDecimal quantity) {}
    public record BatchAllocation(String batchNumber, BigDecimal quantity) {}
    private record CalculatedLine(VariantForSale variant, BigDecimal quantity, BigDecimal available,BigDecimal unitPrice, BigDecimal gross,
                                  BigDecimal discount, BigDecimal tax, BigDecimal total, List<BatchUse> batches, List<String> serials) {}
    private record Header(UUID id, UUID branchId, String receiptNumber, BigDecimal subtotal, BigDecimal discountPercent,
                          BigDecimal discountAmount, BigDecimal taxRate, BigDecimal taxAmount,BigDecimal shippingFee, BigDecimal total,
                          String paymentMethod, BigDecimal amountTendered, BigDecimal changeDue, UUID soldBy, Instant createdAt) {}
    private record OrderSale(UUID id,UUID branchId,String status,BigDecimal subtotal,BigDecimal discountPercent,BigDecimal discountAmount,BigDecimal taxRate,BigDecimal taxAmount,BigDecimal shippingFee,BigDecimal total,BigDecimal paidTotal,boolean reservedOnlineOrder) {}
    private record OrderSaleLine(UUID variantId,BigDecimal quantity,BigDecimal unitPrice,BigDecimal discountAmount,BigDecimal taxAmount,BigDecimal lineTotal) {}
    public record SaleLineRequest(UUID variantId, BigDecimal quantity, List<String> serialNumbers) {}
    public record SaleRequest(UUID branchId, UUID tableId, UUID tabId,UUID customerOrderId, BigDecimal discountPercent,String paymentMethod,String paymentReference, BigDecimal amountTendered, List<SaleLineRequest> lines) {
        public SaleRequest(UUID branchId,UUID tableId,UUID tabId,UUID customerOrderId,BigDecimal discountPercent,BigDecimal amountTendered,List<SaleLineRequest> lines){this(branchId,tableId,tabId,customerOrderId,discountPercent,"CASH",null,amountTendered,lines);}
    }
    public record SaleSummary(UUID id,UUID branchId,String receiptNumber,BigDecimal total,Instant createdAt) {}
    public record ReceiptLine(UUID id, String productName, String variantName, String sku, BigDecimal quantity, BigDecimal unitPrice,
                              BigDecimal discountAmount, BigDecimal taxAmount, BigDecimal lineTotal, List<String> serialNumbers,
                              List<BatchAllocation> batches) {}
    public record Receipt(UUID id, UUID businessId, UUID branchId, String receiptNumber, BigDecimal subtotal,
                          BigDecimal discountPercent, BigDecimal discountAmount, BigDecimal taxRate, BigDecimal taxAmount,BigDecimal shippingFee,
                          BigDecimal total, String paymentMethod, BigDecimal amountTendered, BigDecimal changeDue,
                          String cashierName, Instant createdAt, List<ReceiptLine> lines) {}
}
