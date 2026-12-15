package com.dycommerce.inventory;

import com.dycommerce.business.BusinessPermissionService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/businesses/{businessId}/inventory/recalls")
public class RecallController {
    private final JdbcTemplate jdbc;
    private final BusinessPermissionService permissions;
    public RecallController(JdbcTemplate jdbc,BusinessPermissionService permissions){this.jdbc=jdbc;this.permissions=permissions;}

    @GetMapping
    public List<RecallView> list(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId){
        UUID userId=UUID.fromString(jwt.getSubject());String role=role(userId,businessId);permissions.require(userId,businessId,"MANAGE_INVENTORY");
        String branchFilter="OWNER".equals(role)?"":" AND (r.branch_id IS NULL OR EXISTS(SELECT 1 FROM business_membership_branches mb WHERE mb.business_id=r.business_id AND mb.branch_id=r.branch_id AND mb.user_id=?))";
        Object[] args="OWNER".equals(role)?new Object[]{businessId.toString()}:new Object[]{businessId.toString(),userId.toString()};
        List<RecallRow> rows=jdbc.query("SELECT r.id,r.variant_id,v.sku,p.name,v.name,r.branch_id,br.name,r.tracking_type,r.tracking_code,r.reason,r.status,r.created_at FROM inventory_recalls r JOIN inventory_variants v ON v.id=r.variant_id AND v.business_id=r.business_id JOIN inventory_products p ON p.id=v.product_id AND p.business_id=v.business_id LEFT JOIN business_branches br ON br.id=r.branch_id WHERE r.business_id=?"+branchFilter+" ORDER BY r.created_at DESC",(rs,n)->new RecallRow(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6)==null?null:UUID.fromString(rs.getString(6)),rs.getString(7),rs.getString(8),rs.getString(9),rs.getString(10),rs.getString(11),rs.getTimestamp(12).toInstant()),args);
        return rows.stream().map(row->toView(businessId,row)).toList();
    }

    @PostMapping @ResponseStatus(HttpStatus.CREATED) @Transactional
    public RecallView create(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@Valid @RequestBody RecallRequest input){
        UUID userId=UUID.fromString(jwt.getSubject());String role=role(userId,businessId);permissions.require(userId,businessId,"MANAGE_INVENTORY");
        if(!"BATCH".equals(input.trackingType())&& !"SERIAL".equals(input.trackingType()))throw badRequest("Recall type must be BATCH or SERIAL");
        boolean tracked=jdbc.query("SELECT v.batch_tracked,v.serial_tracked FROM inventory_variants v JOIN inventory_products p ON p.id=v.product_id AND p.business_id=v.business_id WHERE v.id=? AND v.business_id=? AND p.active=TRUE FOR UPDATE",(rs,n)->"BATCH".equals(input.trackingType())?rs.getBoolean(1):rs.getBoolean(2),input.variantId().toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound("Tracked product variant not found"));
        if(!tracked)throw badRequest("The selected variant does not use this tracking type");
        UUID branchId=input.branchId();
        if(branchId!=null)requireBranch(userId,businessId,branchId);else if(!"OWNER".equals(role))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"A manager must limit a recall to an assigned branch");
        if(branchId==null)jdbc.query("SELECT branch_id FROM branch_stock WHERE business_id=? AND variant_id=? ORDER BY branch_id FOR UPDATE",(rs,n)->rs.getString(1),businessId.toString(),input.variantId().toString());
        else jdbc.query("SELECT quantity FROM branch_stock WHERE business_id=? AND variant_id=? AND branch_id=? FOR UPDATE",(rs,n)->rs.getBigDecimal(1),businessId.toString(),input.variantId().toString(),branchId.toString());
        String code=input.trackingCode().trim();
        List<String> matches;
        if("BATCH".equals(input.trackingType())){
            String sql="SELECT batch_number FROM inventory_batches WHERE business_id=? AND variant_id=? AND batch_number=?"+(branchId==null?"":" AND branch_id=?")+" LIMIT 1 FOR UPDATE";
            matches=branchId==null?jdbc.query(sql,(rs,n)->rs.getString(1),businessId.toString(),input.variantId().toString(),code):jdbc.query(sql,(rs,n)->rs.getString(1),businessId.toString(),input.variantId().toString(),code,branchId.toString());
        }else{
            List<SerialRow> serials=jdbc.query("SELECT branch_id FROM inventory_serials WHERE business_id=? AND variant_id=? AND serial_number=? FOR UPDATE",(rs,n)->new SerialRow(UUID.fromString(rs.getString(1))),businessId.toString(),input.variantId().toString(),code);
            if(!serials.isEmpty()){if(branchId!=null&&!serials.get(0).branchId().equals(branchId))throw notFound("Serial not found in that branch");branchId=serials.get(0).branchId();}
            matches=serials.stream().map(row->row.branchId().toString()).toList();
        }
        if(matches.isEmpty())throw notFound("Batch or serial number not found");
        String overlap="SELECT COUNT(*) FROM inventory_recalls WHERE business_id=? AND variant_id=? AND tracking_type=? AND tracking_code=? AND status='ACTIVE' AND (branch_id IS NULL OR ? IS NULL OR branch_id=?)";
        if(jdbc.queryForObject(overlap,Integer.class,businessId.toString(),input.variantId().toString(),input.trackingType(),code,branchId==null?null:branchId.toString(),branchId==null?null:branchId.toString())>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"This batch or serial already has an active recall");
        UUID id=UUID.randomUUID();jdbc.update("INSERT INTO inventory_recalls(id,business_id,variant_id,branch_id,tracking_type,tracking_code,reason,created_by) VALUES(?,?,?,?,?,?,?,?)",id.toString(),businessId.toString(),input.variantId().toString(),branchId==null?null:branchId.toString(),input.trackingType(),code,input.reason().trim(),userId.toString());
        RecallRow row=jdbc.query("SELECT r.id,r.variant_id,v.sku,p.name,v.name,r.branch_id,br.name,r.tracking_type,r.tracking_code,r.reason,r.status,r.created_at FROM inventory_recalls r JOIN inventory_variants v ON v.id=r.variant_id AND v.business_id=r.business_id JOIN inventory_products p ON p.id=v.product_id AND p.business_id=v.business_id LEFT JOIN business_branches br ON br.id=r.branch_id WHERE r.id=? AND r.business_id=?",(rs,n)->new RecallRow(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6)==null?null:UUID.fromString(rs.getString(6)),rs.getString(7),rs.getString(8),rs.getString(9),rs.getString(10),rs.getString(11),rs.getTimestamp(12).toInstant()),id.toString(),businessId.toString()).get(0);
        return toView(businessId,row);
    }

    private RecallView toView(UUID businessId,RecallRow row){
        BigDecimal held;
        if("BATCH".equals(row.trackingType()))held=jdbc.queryForObject("SELECT COALESCE(SUM(quantity),0) FROM inventory_batches ib WHERE ib.business_id=? AND ib.variant_id=? AND ib.batch_number=? AND (? IS NULL OR ib.branch_id=?)",BigDecimal.class,businessId.toString(),row.variantId().toString(),row.trackingCode(),row.branchId()==null?null:row.branchId().toString(),row.branchId()==null?null:row.branchId().toString());
        else held=BigDecimal.valueOf(jdbc.queryForObject("SELECT COUNT(*) FROM inventory_serials s WHERE s.business_id=? AND s.variant_id=? AND s.serial_number=? AND s.status='IN_STOCK' AND (? IS NULL OR s.branch_id=?)",Integer.class,businessId.toString(),row.variantId().toString(),row.trackingCode(),row.branchId()==null?null:row.branchId().toString(),row.branchId()==null?null:row.branchId().toString()));
        String sql="BATCH".equals(row.trackingType())?"SELECT DISTINCT s.id,s.receipt_number,s.created_at,COALESCE(c.name,'Walk-in') FROM sale_item_batch_allocations a JOIN sale_items si ON si.id=a.sale_item_id AND si.business_id=? JOIN sales s ON s.id=si.sale_id AND s.business_id=si.business_id LEFT JOIN customer_orders o ON o.id=s.customer_order_id AND o.business_id=s.business_id LEFT JOIN customers c ON c.id=o.customer_id AND c.business_id=o.business_id WHERE a.variant_id=? AND a.batch_number=? AND (? IS NULL OR a.branch_id=?) ORDER BY s.created_at DESC":"SELECT DISTINCT s.id,s.receipt_number,s.created_at,COALESCE(c.name,'Walk-in') FROM sale_item_serial_allocations a JOIN sale_items si ON si.id=a.sale_item_id AND si.business_id=? JOIN sales s ON s.id=si.sale_id AND s.business_id=si.business_id LEFT JOIN customer_orders o ON o.id=s.customer_order_id AND o.business_id=s.business_id LEFT JOIN customers c ON c.id=o.customer_id AND c.business_id=o.business_id WHERE si.variant_id=? AND a.serial_number=? AND (? IS NULL OR s.branch_id=?) ORDER BY s.created_at DESC";
        List<AffectedSale> sales=jdbc.query(sql,(rs,n)->new AffectedSale(UUID.fromString(rs.getString(1)),rs.getString(2),rs.getTimestamp(3).toInstant(),rs.getString(4)),businessId.toString(),row.variantId().toString(),row.trackingCode(),row.branchId()==null?null:row.branchId().toString(),row.branchId()==null?null:row.branchId().toString());
        return new RecallView(row.id(),row.variantId(),row.productName(),row.variantName(),row.sku(),row.branchId(),row.branchName(),row.trackingType(),row.trackingCode(),row.reason(),row.status(),held,row.createdAt(),sales);
    }
    private String role(UUID userId,UUID businessId){return jdbc.query("SELECT role FROM business_memberships WHERE user_id=? AND business_id=?",(rs,n)->rs.getString(1),userId.toString(),businessId.toString()).stream().findFirst().orElseThrow(this::notFound);}
    private void requireBranch(UUID userId,UUID businessId,UUID branchId){String role=role(userId,businessId);int count="OWNER".equals(role)?jdbc.queryForObject("SELECT COUNT(*) FROM business_branches WHERE id=? AND business_id=?",Integer.class,branchId.toString(),businessId.toString()):jdbc.queryForObject("SELECT COUNT(*) FROM business_membership_branches WHERE user_id=? AND business_id=? AND branch_id=?",Integer.class,userId.toString(),businessId.toString(),branchId.toString());if(count==0)throw notFound("Branch not found");}
    private ResponseStatusException notFound(){return notFound("Business not found");}
    private ResponseStatusException notFound(String message){return new ResponseStatusException(HttpStatus.NOT_FOUND,message);}
    private ResponseStatusException badRequest(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
    public record RecallRequest(@NotNull UUID variantId,@NotBlank @Pattern(regexp="^(BATCH|SERIAL)$") String trackingType,@NotBlank @Size(max=120) String trackingCode,UUID branchId,@NotBlank @Size(max=500) String reason){}
    public record RecallView(UUID id,UUID variantId,String productName,String variantName,String sku,UUID branchId,String branchName,String trackingType,String trackingCode,String reason,String status,BigDecimal heldQuantity,Instant createdAt,List<AffectedSale> affectedSales){}
    public record AffectedSale(UUID saleId,String receiptNumber,Instant soldAt,String customerName){}
    private record RecallRow(UUID id,UUID variantId,String sku,String productName,String variantName,UUID branchId,String branchName,String trackingType,String trackingCode,String reason,String status,Instant createdAt){}
    private record SerialRow(UUID branchId){}
}
