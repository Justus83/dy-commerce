package com.dycommerce.inventory;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.dycommerce.business.BusinessService;
import com.dycommerce.business.BusinessPermissionService;
import com.dycommerce.audit.BusinessActivityService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class InventoryService {
    private final JdbcTemplate jdbc;
    private final BusinessService businesses;
    private final BusinessPermissionService permissions;
    private final BusinessActivityService activity;

    public InventoryService(JdbcTemplate jdbc, BusinessService businesses, BusinessPermissionService permissions, BusinessActivityService activity) {
        this.jdbc = jdbc;
        this.businesses = businesses;
        this.permissions = permissions;
        this.activity = activity;
    }

    public Overview overview(UUID userId, UUID businessId) {
        String role = roleFor(userId, businessId);
        List<BusinessService.BranchSummary> branches = businesses.listBranches(userId, businessId);
        List<NamedItem> categories = namedItems("inventory_categories", businessId);
        List<NamedItem> brands = namedItems("inventory_brands", businessId);
        List<SupplierSummary> suppliers = jdbc.query("SELECT id, name, email, phone FROM inventory_suppliers WHERE business_id = ? ORDER BY name",
                (rs, n) -> new SupplierSummary(UUID.fromString(rs.getString("id")), rs.getString("name"), rs.getString("email"), rs.getString("phone")), businessId.toString());
        List<ProductRow> products = jdbc.query("""
                SELECT p.id, p.name, p.description, p.image_url, c.id category_id, c.name category_name,
                       b.id brand_id, b.name brand_name
                FROM inventory_products p
                LEFT JOIN inventory_categories c ON c.id = p.category_id AND c.business_id = p.business_id
                LEFT JOIN inventory_brands b ON b.id = p.brand_id AND b.business_id = p.business_id
                WHERE p.business_id = ? AND p.active = TRUE ORDER BY p.name
                """, (rs, n) -> new ProductRow(UUID.fromString(rs.getString("id")), rs.getString("name"), rs.getString("description"),
                rs.getString("image_url"), uuidOrNull(rs.getString("category_id")), rs.getString("category_name"), uuidOrNull(rs.getString("brand_id")), rs.getString("brand_name")), businessId.toString());
        List<ProductSummary> summaries = new ArrayList<>();
        for (ProductRow product : products) summaries.add(new ProductSummary(product.id(), product.name(), product.description(),
                product.categoryId(), product.categoryName(), product.brandId(), product.brandName(), product.imageUrl(), variants(userId, businessId, product.id(), branches)));
        List<MovementSummary> movements = jdbc.query("""
                SELECT sm.id, sm.branch_id, p.name product_name, v.name variant_name, v.sku, br.name branch_name,
                       sm.movement_type, sm.quantity_delta, sm.quantity_after, sm.reason,
                       s.name supplier_name, COALESCE(u.full_name, 'Online storefront') full_name, sm.created_at
                FROM stock_movements sm
                JOIN inventory_variants v ON v.id = sm.variant_id AND v.business_id = sm.business_id
                JOIN inventory_products p ON p.id = v.product_id AND p.business_id = v.business_id
                JOIN business_branches br ON br.id = sm.branch_id AND br.business_id = sm.business_id
                LEFT JOIN app_users u ON u.id = sm.created_by
                LEFT JOIN inventory_suppliers s ON s.id = sm.supplier_id
                WHERE sm.business_id = ?
                ORDER BY sm.created_at DESC LIMIT 100
                """, (rs, n) -> new MovementSummary(UUID.fromString(rs.getString("id")), UUID.fromString(rs.getString("branch_id")), rs.getString("product_name"), rs.getString("variant_name"),
                rs.getString("sku"), rs.getString("branch_name"), rs.getString("movement_type"), rs.getBigDecimal("quantity_delta"),
                rs.getBigDecimal("quantity_after"), rs.getString("reason"), rs.getString("supplier_name"), rs.getString("full_name"),
                rs.getTimestamp("created_at").toInstant()), businessId.toString());
        if (!"OWNER".equals(role)) {
            List<UUID> accessible = branches.stream().map(BusinessService.BranchSummary::id).toList();
            movements = movements.stream().filter(m -> accessible.contains(m.branchId())).toList();
        }
        return new Overview(categories, brands, suppliers, branches, summaries, movements);
    }

    @Transactional
    public NamedItem createCategory(UUID userId, UUID businessId, String rawName) {
        requireManager(userId, businessId);
        return createNamed("inventory_categories", businessId, rawName);
    }

    @Transactional
    public NamedItem createBrand(UUID userId, UUID businessId, String rawName) {
        requireManager(userId, businessId);
        return createNamed("inventory_brands", businessId, rawName);
    }

    private NamedItem createNamed(String table, UUID businessId, String rawName) {
        String name = rawName.trim();
        UUID id = UUID.randomUUID();
        try { jdbc.update("INSERT INTO " + table + " (id, business_id, name) VALUES (?, ?, ?)", id.toString(), businessId.toString(), name); }
        catch (DuplicateKeyException ex) { throw conflict("That name already exists in this business"); }
        return new NamedItem(id, name);
    }

    @Transactional
    public SupplierSummary createSupplier(UUID userId, UUID businessId, SupplierInput input) {
        requireManager(userId, businessId);
        UUID id = UUID.randomUUID();
        try { jdbc.update("INSERT INTO inventory_suppliers (id, business_id, name, email, phone) VALUES (?, ?, ?, ?, ?)",
                id.toString(), businessId.toString(), input.name().trim(), clean(input.email()), clean(input.phone())); }
        catch (DuplicateKeyException ex) { throw conflict("A supplier with this name already exists in this business"); }
        return new SupplierSummary(id, input.name().trim(), clean(input.email()), clean(input.phone()));
    }

    @Transactional
    public ProductSummary createProduct(UUID userId, UUID businessId, ProductInput input) {
        requireManager(userId, businessId);
        validateReferences(businessId, input.categoryId(), input.brandId());
        validateTracking(input.batchTracked(), input.serialTracked(), input.warrantyMonths());
        boolean batchTracked = input.batchTracked() || "PHARMACY".equals(businessType(businessId));
        ScaleConfig scale=scaleConfig(input.scaleBarcodePrefix(),input.scalePlu(),input.unitOfMeasure(),batchTracked,input.serialTracked(),input.scaleBarcodeMode());
        UUID productId = UUID.randomUUID();
        UUID variantId = UUID.randomUUID();
        try {
            jdbc.update("INSERT INTO inventory_products (id, business_id, category_id, brand_id, name, description, image_url) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    productId.toString(), businessId.toString(), stringId(input.categoryId()), stringId(input.brandId()), input.name().trim(), clean(input.description()), nullable(input.imageUrl()));
            jdbc.update("INSERT INTO inventory_variants (id, business_id, product_id, name, sku, barcode, cost_price, selling_price, low_stock_level, color, size_label, unit_of_measure, batch_tracked, serial_tracked, warranty_months, scale_barcode_prefix, scale_plu,scale_barcode_mode) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    variantId.toString(), businessId.toString(), productId.toString(), cleanOr(input.variantName(), "Standard"), input.sku().trim().toUpperCase(Locale.ROOT),
                    nullable(input.barcode()), input.costPrice(), input.sellingPrice(), input.lowStockLevel(), clean(input.color()), clean(input.size()),
                    cleanOr(input.unitOfMeasure(), "each"), batchTracked, input.serialTracked(), input.warrantyMonths(),scale.prefix(),scale.plu(),scale.mode());
        } catch (DuplicateKeyException ex) { throw conflict("The SKU or barcode already exists in this business"); }
        ProductRow row = new ProductRow(productId, input.name().trim(), clean(input.description()), nullable(input.imageUrl()), input.categoryId(), categoryName(businessId, input.categoryId()), input.brandId(), brandName(businessId, input.brandId()));
        return new ProductSummary(row.id(), row.name(), row.description(), row.categoryId(), row.categoryName(), row.brandId(), row.brandName(), row.imageUrl(),
                List.of(new VariantSummary(variantId, cleanOr(input.variantName(), "Standard"), input.sku().trim().toUpperCase(Locale.ROOT), nullable(input.barcode()),
                        input.costPrice(), input.sellingPrice(), input.lowStockLevel(), clean(input.color()), clean(input.size()), cleanOr(input.unitOfMeasure(), "each"), batchTracked, input.serialTracked(), input.warrantyMonths(),scale.prefix(),scale.plu(),scale.mode(), List.of())));
    }

    @Transactional
    public VariantSummary addVariant(UUID userId, UUID businessId, UUID productId, VariantInput input) {
        requireManager(userId, businessId);
        validateTracking(input.batchTracked(), input.serialTracked(), input.warrantyMonths());
        boolean batchTracked = input.batchTracked() || "PHARMACY".equals(businessType(businessId));
        ScaleConfig scale=scaleConfig(input.scaleBarcodePrefix(),input.scalePlu(),input.unitOfMeasure(),batchTracked,input.serialTracked(),input.scaleBarcodeMode());
        if (jdbc.queryForObject("SELECT COUNT(*) FROM inventory_products WHERE id = ? AND business_id = ? AND active = TRUE", Integer.class, productId.toString(), businessId.toString()) == 0)
            throw notFound("Product not found");
        UUID variantId = UUID.randomUUID();
        try { jdbc.update("INSERT INTO inventory_variants (id, business_id, product_id, name, sku, barcode, cost_price, selling_price, low_stock_level, color, size_label, unit_of_measure, batch_tracked, serial_tracked, warranty_months, scale_barcode_prefix, scale_plu,scale_barcode_mode) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                variantId.toString(), businessId.toString(), productId.toString(), input.name().trim(), input.sku().trim().toUpperCase(Locale.ROOT), nullable(input.barcode()),
                input.costPrice(), input.sellingPrice(), input.lowStockLevel(), clean(input.color()), clean(input.size()), cleanOr(input.unitOfMeasure(), "each"),
                batchTracked, input.serialTracked(), input.warrantyMonths(),scale.prefix(),scale.plu(),scale.mode()); }
        catch (DuplicateKeyException ex) { throw conflict("The SKU or barcode already exists in this business"); }
        return new VariantSummary(variantId, input.name().trim(), input.sku().trim().toUpperCase(Locale.ROOT), nullable(input.barcode()), input.costPrice(), input.sellingPrice(), input.lowStockLevel(), clean(input.color()), clean(input.size()), cleanOr(input.unitOfMeasure(), "each"), batchTracked, input.serialTracked(), input.warrantyMonths(),scale.prefix(),scale.plu(),scale.mode(), List.of());
    }

    @Transactional
    public MovementSummary moveStock(UUID userId, UUID businessId, StockInput input) {
        requireManager(userId, businessId);
        requireBranchAccess(userId, businessId, input.branchId());
        if (!"RECEIVE".equals(input.movementType()) && !"ADJUSTMENT".equals(input.movementType())) throw badRequest("Movement must be RECEIVE or ADJUSTMENT");
        if (input.quantity().signum() < 0 || ("RECEIVE".equals(input.movementType()) && input.quantity().signum() <= 0)) throw badRequest("Enter a valid positive quantity");
        if (jdbc.queryForObject("SELECT COUNT(*) FROM inventory_variants WHERE id = ? AND business_id = ?", Integer.class, input.variantId().toString(), businessId.toString()) == 0)
            throw notFound("Product variant not found");
        if (input.supplierId() != null && jdbc.queryForObject("SELECT COUNT(*) FROM inventory_suppliers WHERE id = ? AND business_id = ?", Integer.class, input.supplierId().toString(), businessId.toString()) == 0)
            throw badRequest("Supplier does not belong to this business");

        VariantTracking tracking = jdbc.query("SELECT batch_tracked, serial_tracked, warranty_months FROM inventory_variants WHERE id = ? AND business_id = ?", (rs, n) -> new VariantTracking(rs.getBoolean(1), rs.getBoolean(2), rs.getInt(3)), input.variantId().toString(), businessId.toString()).stream().findFirst().orElseThrow(() -> notFound("Product variant not found"));
        if ("RECEIVE".equals(input.movementType()) && tracking.batchTracked()) {
            if (input.batchNumber() == null || input.batchNumber().isBlank() || input.expiryDate() == null || !input.expiryDate().isAfter(LocalDate.now()))
                throw badRequest("Pharmacy stock requires a batch number and a future expiry date");
        }
        if ("ADJUSTMENT".equals(input.movementType()) && (tracking.batchTracked() || tracking.serialTracked()))
            throw badRequest("Adjust tracked stock through its batch or serial records");
        if ("RECEIVE".equals(input.movementType()) && tracking.serialTracked()) {
            if (input.quantity().stripTrailingZeros().scale() > 0 || input.serialNumbers() == null || input.serialNumbers().size() != input.quantity().intValue())
                throw badRequest("Enter one unique serial/IMEI number for every unit received");
            if (input.serialNumbers().stream().filter(s -> s != null && !s.isBlank()).distinct().count() != input.quantity().intValue())
                throw badRequest("Serial/IMEI numbers must be present and unique");
        }

        BigDecimal current = jdbc.query("SELECT quantity FROM branch_stock WHERE business_id = ? AND branch_id = ? AND variant_id = ? FOR UPDATE",
                (rs, n) -> rs.getBigDecimal(1), businessId.toString(), input.branchId().toString(), input.variantId().toString()).stream().findFirst().orElse(BigDecimal.ZERO);
        BigDecimal next = "RECEIVE".equals(input.movementType()) ? current.add(input.quantity()) : input.quantity();
        BigDecimal delta = next.subtract(current);
        jdbc.update("INSERT INTO branch_stock (business_id, branch_id, variant_id, quantity) VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE quantity = VALUES(quantity)",
                businessId.toString(), input.branchId().toString(), input.variantId().toString(), next);
        if ("RECEIVE".equals(input.movementType()) && tracking.batchTracked()) {
            try { jdbc.update("INSERT INTO inventory_batches (id, business_id, branch_id, variant_id, supplier_id, batch_number, expiry_date, quantity) VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE quantity = quantity + VALUES(quantity), supplier_id = VALUES(supplier_id), expiry_date = VALUES(expiry_date)",
                    UUID.randomUUID().toString(), businessId.toString(), input.branchId().toString(), input.variantId().toString(), stringId(input.supplierId()), input.batchNumber().trim(), input.expiryDate(), input.quantity()); }
            catch (DuplicateKeyException ex) { throw conflict("Could not add this batch; check its number and expiry date"); }
        }
        if ("RECEIVE".equals(input.movementType()) && tracking.serialTracked()) {
            for (String serial : input.serialNumbers()) jdbc.update("INSERT INTO inventory_serials (id, business_id, branch_id, variant_id, serial_number, warranty_months,supplier_id) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    UUID.randomUUID().toString(), businessId.toString(), input.branchId().toString(), input.variantId().toString(), serial.trim(), tracking.warrantyMonths(), stringId(input.supplierId()));
        }
        UUID movementId = UUID.randomUUID();
        Instant now = Instant.now();
        jdbc.update("INSERT INTO stock_movements (id, business_id, branch_id, variant_id, movement_type, quantity_delta, quantity_after, reason, supplier_id, created_by, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                movementId.toString(), businessId.toString(), input.branchId().toString(), input.variantId().toString(), input.movementType(), delta, next,
                input.reason().trim(), stringId(input.supplierId()), userId.toString(), Timestamp.from(now));
        activity.record(businessId,userId,"INVENTORY_"+input.movementType(),"STOCK_MOVEMENT",movementId,input.movementType()+" "+input.quantity().toPlainString()+" units; balance "+next.toPlainString());
        return movement(businessId, movementId);
    }

    private List<VariantSummary> variants(UUID userId, UUID businessId, UUID productId, List<BusinessService.BranchSummary> branches) {
        List<VariantRow> variants = jdbc.query("SELECT id, name, sku, barcode, cost_price, selling_price, low_stock_level, color, size_label, unit_of_measure, batch_tracked, serial_tracked, warranty_months,scale_barcode_prefix,scale_plu,scale_barcode_mode FROM inventory_variants WHERE business_id = ? AND product_id = ? ORDER BY name",
                (rs, n) -> new VariantRow(UUID.fromString(rs.getString("id")), rs.getString("name"), rs.getString("sku"), rs.getString("barcode"), rs.getBigDecimal("cost_price"), rs.getBigDecimal("selling_price"), rs.getBigDecimal("low_stock_level"), rs.getString("color"), rs.getString("size_label"), rs.getString("unit_of_measure"), rs.getBoolean("batch_tracked"), rs.getBoolean("serial_tracked"), rs.getInt("warranty_months"),rs.getString("scale_barcode_prefix"),rs.getString("scale_plu"),rs.getString("scale_barcode_mode")), businessId.toString(), productId.toString());
        return variants.stream().map(v -> new VariantSummary(v.id(), v.name(), v.sku(), v.barcode(), v.costPrice(), v.sellingPrice(), v.lowStockLevel(), v.color(), v.size(), v.unit(), v.batchTracked(), v.serialTracked(), v.warrantyMonths(),v.scalePrefix(),v.scalePlu(),v.scaleMode(),
                branches.stream().map(branch -> new BranchQuantity(branch.id(), branch.name(), jdbc.query("SELECT quantity FROM branch_stock WHERE business_id = ? AND branch_id = ? AND variant_id = ?",
                        (rs, n) -> rs.getBigDecimal(1), businessId.toString(), branch.id().toString(), v.id().toString()).stream().findFirst().orElse(BigDecimal.ZERO),
                        jdbc.query("SELECT serial_number FROM inventory_serials WHERE business_id = ? AND branch_id = ? AND variant_id = ? AND status = 'IN_STOCK' ORDER BY serial_number", (rs, n) -> rs.getString(1), businessId.toString(), branch.id().toString(), v.id().toString()),
                        jdbc.query("SELECT batch_number, expiry_date, quantity FROM inventory_batches WHERE business_id = ? AND branch_id = ? AND variant_id = ? ORDER BY expiry_date", (rs, n) -> new BatchSummary(rs.getString(1), rs.getDate(2).toLocalDate(), rs.getBigDecimal(3)), businessId.toString(), branch.id().toString(), v.id().toString()))).toList())).toList();
    }

    private MovementSummary movement(UUID businessId, UUID id) {
        return jdbc.query("""
                SELECT sm.id, sm.branch_id, p.name product_name, v.name variant_name, v.sku, br.name branch_name,
                       sm.movement_type, sm.quantity_delta, sm.quantity_after, sm.reason, s.name supplier_name,
                       u.full_name, sm.created_at
                FROM stock_movements sm JOIN inventory_variants v ON v.id = sm.variant_id AND v.business_id = sm.business_id
                JOIN inventory_products p ON p.id = v.product_id AND p.business_id = v.business_id
                JOIN business_branches br ON br.id = sm.branch_id AND br.business_id = sm.business_id
                JOIN app_users u ON u.id = sm.created_by LEFT JOIN inventory_suppliers s ON s.id = sm.supplier_id
                WHERE sm.business_id = ? AND sm.id = ?
                """, (rs, n) -> new MovementSummary(UUID.fromString(rs.getString("id")), UUID.fromString(rs.getString("branch_id")), rs.getString("product_name"), rs.getString("variant_name"), rs.getString("sku"), rs.getString("branch_name"), rs.getString("movement_type"), rs.getBigDecimal("quantity_delta"), rs.getBigDecimal("quantity_after"), rs.getString("reason"), rs.getString("supplier_name"), rs.getString("full_name"), rs.getTimestamp("created_at").toInstant()), businessId.toString(), id.toString())
                .stream().findFirst().orElseThrow(() -> notFound("Stock movement not found"));
    }

    private List<NamedItem> namedItems(String table, UUID businessId) {
        return jdbc.query("SELECT id, name FROM " + table + " WHERE business_id = ? ORDER BY name",
                (rs, n) -> new NamedItem(UUID.fromString(rs.getString("id")), rs.getString("name")), businessId.toString());
    }

    private void validateReferences(UUID businessId, UUID categoryId, UUID brandId) {
        if (categoryId != null && jdbc.queryForObject("SELECT COUNT(*) FROM inventory_categories WHERE business_id = ? AND id = ?", Integer.class, businessId.toString(), categoryId.toString()) == 0) throw badRequest("Category does not belong to this business");
        if (brandId != null && jdbc.queryForObject("SELECT COUNT(*) FROM inventory_brands WHERE business_id = ? AND id = ?", Integer.class, businessId.toString(), brandId.toString()) == 0) throw badRequest("Brand does not belong to this business");
    }

    private void requireBranchAccess(UUID userId, UUID businessId, UUID branchId) {
        String role = roleFor(userId, businessId);
        String sql = "OWNER".equals(role) ? "SELECT COUNT(*) FROM business_branches WHERE business_id = ? AND id = ?" : "SELECT COUNT(*) FROM business_membership_branches WHERE business_id = ? AND branch_id = ? AND user_id = ?";
        int count = "OWNER".equals(role) ? jdbc.queryForObject(sql, Integer.class, businessId.toString(), branchId.toString()) : jdbc.queryForObject(sql, Integer.class, businessId.toString(), branchId.toString(), userId.toString());
        if (count == 0) throw notFound("Branch not found");
    }

    private String roleFor(UUID userId, UUID businessId) {
        return jdbc.query("SELECT role FROM business_memberships WHERE business_id = ? AND user_id = ?", (rs, n) -> rs.getString(1), businessId.toString(), userId.toString()).stream().findFirst().orElseThrow(() -> notFound("Business not found"));
    }

    private void requireManager(UUID userId, UUID businessId) {
        permissions.require(userId, businessId, "MANAGE_INVENTORY");
    }

    private String businessType(UUID businessId) { return jdbc.queryForObject("SELECT business_type FROM businesses WHERE id = ?", String.class, businessId.toString()); }
    private void validateTracking(boolean batchTracked, boolean serialTracked, int warrantyMonths) {
        if (batchTracked && serialTracked) throw badRequest("A variant cannot use both batch and serial tracking");
        if (warrantyMonths < 0 || warrantyMonths > 120) throw badRequest("Warranty must be between 0 and 120 months");
    }
    private ScaleConfig scaleConfig(String prefix,String plu,String unit,boolean batchTracked,boolean serialTracked,String rawMode){String p=nullable(prefix),code=nullable(plu),mode=cleanOr(rawMode,"WEIGHT").toUpperCase(Locale.ROOT);if(!List.of("WEIGHT","PRICE").contains(mode))throw badRequest("Scale barcode mode must be WEIGHT or PRICE");if(p==null&&code==null)return new ScaleConfig(null,null,mode);if(p==null||code==null||!p.matches("2[0-9]")||!code.matches("\\d{5}"))throw badRequest("Scale labels require a two-digit in-store prefix from 20 to 29 and five-digit PLU");String u=cleanOr(unit,"each");if(!List.of("kg","g","mg","lb","oz").contains(u)||batchTracked||serialTracked)throw badRequest("Scale barcode variants must use a mass unit (kg, g, mg, lb, or oz) and cannot use batch or serial tracking");return new ScaleConfig(p,code,mode);}

    private String categoryName(UUID businessId, UUID id) { return lookupName("inventory_categories", businessId, id); }
    private String brandName(UUID businessId, UUID id) { return lookupName("inventory_brands", businessId, id); }
    private String lookupName(String table, UUID businessId, UUID id) { return id == null ? null : jdbc.query("SELECT name FROM " + table + " WHERE business_id = ? AND id = ?", (rs, n) -> rs.getString(1), businessId.toString(), id.toString()).stream().findFirst().orElse(null); }
    private UUID uuidOrNull(String value) { return value == null ? null : UUID.fromString(value); }
    private String stringId(UUID id) { return id == null ? null : id.toString(); }
    private String nullable(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private String clean(String value) { return value == null ? "" : value.trim(); }
    private String cleanOr(String value, String fallback) { return value == null || value.isBlank() ? fallback : value.trim(); }
    private ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
    private ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }

    private record ProductRow(UUID id, String name, String description, String imageUrl, UUID categoryId, String categoryName, UUID brandId, String brandName) {}
    private record VariantRow(UUID id, String name, String sku, String barcode, BigDecimal costPrice, BigDecimal sellingPrice, BigDecimal lowStockLevel, String color, String size, String unit, boolean batchTracked, boolean serialTracked, int warrantyMonths,String scalePrefix,String scalePlu,String scaleMode) {}
    private record ScaleConfig(String prefix,String plu,String mode){}
    private record VariantTracking(boolean batchTracked, boolean serialTracked, int warrantyMonths) {}
    public record NamedItem(UUID id, String name) {}
    public record SupplierSummary(UUID id, String name, String email, String phone) {}
    public record BatchSummary(String batchNumber, LocalDate expiryDate, BigDecimal quantity) {}
    public record BranchQuantity(UUID branchId, String branchName, BigDecimal quantity, List<String> serialNumbers, List<BatchSummary> batches) {}
    public record VariantSummary(UUID id, String name, String sku, String barcode, BigDecimal costPrice, BigDecimal sellingPrice, BigDecimal lowStockLevel, String color, String size, String unitOfMeasure, boolean batchTracked, boolean serialTracked, int warrantyMonths,String scaleBarcodePrefix,String scalePlu,String scaleBarcodeMode, List<BranchQuantity> stock) {}
    public record ProductSummary(UUID id, String name, String description, UUID categoryId, String categoryName, UUID brandId, String brandName, String imageUrl, List<VariantSummary> variants) {}
    public record MovementSummary(UUID id, UUID branchId, String productName, String variantName, String sku, String branchName, String movementType, BigDecimal quantityDelta, BigDecimal quantityAfter, String reason, String supplierName, String createdByName, Instant createdAt) {}
    public record Overview(List<NamedItem> categories, List<NamedItem> brands, List<SupplierSummary> suppliers, List<BusinessService.BranchSummary> branches, List<ProductSummary> products, List<MovementSummary> movements) {}
    public record SupplierInput(String name, String email, String phone) {}
    public record ProductInput(UUID categoryId, UUID brandId, String name, String description, String variantName, String sku, String barcode, BigDecimal costPrice, BigDecimal sellingPrice, BigDecimal lowStockLevel, String color, String size, String unitOfMeasure, boolean batchTracked, boolean serialTracked, int warrantyMonths,String scaleBarcodePrefix,String scalePlu,String imageUrl,String scaleBarcodeMode) {}
    public record VariantInput(String name, String sku, String barcode, BigDecimal costPrice, BigDecimal sellingPrice, BigDecimal lowStockLevel, String color, String size, String unitOfMeasure, boolean batchTracked, boolean serialTracked, int warrantyMonths,String scaleBarcodePrefix,String scalePlu,String scaleBarcodeMode) {}
    public record StockInput(UUID branchId, UUID variantId, String movementType, BigDecimal quantity, String reason, UUID supplierId, String batchNumber, LocalDate expiryDate, List<String> serialNumbers) {}
}
