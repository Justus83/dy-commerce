package com.dycommerce.storefront;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/storefront")
public class StorefrontController {
    private final JdbcTemplate jdbc;
    private final com.dycommerce.notifications.BusinessNotificationService notifications;
    public StorefrontController(JdbcTemplate jdbc,com.dycommerce.notifications.BusinessNotificationService notifications) { this.jdbc = jdbc;this.notifications=notifications; }

    @GetMapping("/{businessId}")
    public Storefront catalog(@PathVariable UUID businessId,@RequestParam(required=false) UUID branchId) {
        Storefront store = jdbc.query("SELECT name,logo_url,currency,contact_email,contact_phone FROM businesses WHERE id=? AND storefront_enabled=TRUE",
                (rs,n)->new Storefront(businessId,rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),List.of(),List.of(),true,false,BigDecimal.ZERO,""),businessId.toString())
                .stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Storefront not found"));
        DeliverySettings delivery=deliverySettings(businessId);
        List<StoreBranch> branches=jdbc.query("SELECT id,name FROM business_branches WHERE business_id=? ORDER BY name",
                (rs,n)->new StoreBranch(UUID.fromString(rs.getString(1)),rs.getString(2)),businessId.toString());
        if(branchId!=null && jdbc.queryForObject("SELECT COUNT(*) FROM business_branches WHERE id=? AND business_id=?",Integer.class,branchId.toString(),businessId.toString())==0) throw notFound();
        List<StoreProduct> products=jdbc.query("""
                SELECT p.id,v.id,p.name,p.description,p.image_url,v.name,v.sku,v.selling_price,v.color,v.size_label,v.unit_of_measure,
                       CASE WHEN v.batch_tracked THEN COALESCE((SELECT SUM(ib.quantity) FROM inventory_batches ib WHERE ib.business_id=v.business_id AND ib.variant_id=v.id AND (? IS NULL OR ib.branch_id=?) AND ib.expiry_date>=CURRENT_DATE AND NOT EXISTS(SELECT 1 FROM inventory_recalls r WHERE r.business_id=ib.business_id AND r.variant_id=ib.variant_id AND r.tracking_type='BATCH' AND r.tracking_code=ib.batch_number AND r.status='ACTIVE' AND (r.branch_id IS NULL OR r.branch_id=ib.branch_id))),0)
                            WHEN v.serial_tracked THEN COALESCE((SELECT COUNT(*) FROM inventory_serials s WHERE s.business_id=v.business_id AND s.variant_id=v.id AND (? IS NULL OR s.branch_id=?) AND s.status='IN_STOCK' AND NOT EXISTS(SELECT 1 FROM inventory_recalls r WHERE r.business_id=s.business_id AND r.variant_id=s.variant_id AND r.tracking_type='SERIAL' AND r.tracking_code=s.serial_number AND r.status='ACTIVE' AND (r.branch_id IS NULL OR r.branch_id=s.branch_id))),0)
                            ELSE COALESCE(SUM(CASE WHEN ? IS NULL OR bs.branch_id=? THEN bs.quantity ELSE 0 END),0) END available
                FROM inventory_products p JOIN inventory_variants v ON v.product_id=p.id AND v.business_id=p.business_id
                LEFT JOIN branch_stock bs ON bs.business_id=v.business_id AND bs.variant_id=v.id
                WHERE p.business_id=? AND p.active=TRUE GROUP BY p.id,v.id,p.name,p.description,p.image_url,v.name,v.sku,v.selling_price,v.color,v.size_label,v.unit_of_measure,v.batch_tracked,v.serial_tracked
                HAVING available>0 ORDER BY p.name,v.name
                """,(rs,n)->new StoreProduct(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6),rs.getString(7),rs.getBigDecimal(8),rs.getString(9),rs.getString(10),rs.getString(11),rs.getBigDecimal(12)),branchId==null?null:branchId.toString(),branchId==null?null:branchId.toString(),branchId==null?null:branchId.toString(),branchId==null?null:branchId.toString(),branchId==null?null:branchId.toString(),branchId==null?null:branchId.toString(),businessId.toString());
        return new Storefront(store.businessId(),store.name(),store.logoUrl(),store.currency(),store.email(),store.phone(),branches,products,delivery.pickupEnabled(),delivery.deliveryEnabled(),delivery.deliveryFee(),delivery.instructions());
    }

    @PostMapping("/{businessId}/orders") @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public StoreOrder checkout(@PathVariable UUID businessId,@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Checkout input) {
        enabled(businessId);
        if(jdbc.queryForObject("SELECT COUNT(*) FROM business_branches WHERE id=? AND business_id=?",Integer.class,input.branchId().toString(),businessId.toString())==0) throw notFound();
        DeliverySettings delivery=deliverySettings(businessId);
        if(!List.of("PICKUP","DELIVERY").contains(input.deliveryMethod()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Fulfillment must be PICKUP or DELIVERY");
        boolean isDelivery="DELIVERY".equals(input.deliveryMethod());
        if((isDelivery&&!delivery.deliveryEnabled())||(!isDelivery&&!delivery.pickupEnabled()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"This fulfillment option is not available");
        String address=isDelivery?blank(input.deliveryAddress()):null;
        if(isDelivery&&(address==null||address.length()>500))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter a delivery address of up to 500 characters");
        BigDecimal shippingFee=isDelivery?delivery.deliveryFee():BigDecimal.ZERO;
        UUID accountUser=jwt==null?null:UUID.fromString(jwt.getSubject());
        Account account=accountUser==null?null:jdbc.query("SELECT full_name,email FROM app_users WHERE id=?",(rs,n)->new Account(rs.getString(1),rs.getString(2)),accountUser.toString()).stream().findFirst().orElse(null);
        if(accountUser!=null&&account==null)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Customer account is unavailable");
        String customerName=account==null?input.name().trim():account.name();String customerEmail=account==null?blank(input.email()):account.email();
        UUID customerId=accountUser==null?UUID.randomUUID():jdbc.query("SELECT id FROM customers WHERE business_id=? AND account_user_id=?",(rs,n)->UUID.fromString(rs.getString(1)),businessId.toString(),accountUser.toString()).stream().findFirst().orElseGet(UUID::randomUUID);
        if(accountUser==null||jdbc.queryForObject("SELECT COUNT(*) FROM customers WHERE id=?",Integer.class,customerId.toString())==0)jdbc.update("INSERT INTO customers(id,business_id,name,email,phone,account_user_id) VALUES(?,?,?,?,?,?)",customerId.toString(),businessId.toString(),customerName,customerEmail,blank(input.phone()),accountUser==null?null:accountUser.toString());
        else jdbc.update("UPDATE customers SET name=?,email=?,phone=? WHERE id=? AND business_id=?",customerName,customerEmail,blank(input.phone()),customerId.toString(),businessId.toString());
        UUID orderId=UUID.randomUUID(),tracking=UUID.randomUUID();
        String number="WEB-"+orderId.toString().substring(0,8).toUpperCase(); BigDecimal total=BigDecimal.ZERO;
        java.util.Map<UUID,BigDecimal> quantities=new java.util.LinkedHashMap<>();
        for(CheckoutLine line:input.lines()) quantities.merge(line.variantId(),line.quantity(),BigDecimal::add);
        java.util.List<UUID> variantIds=quantities.keySet().stream().sorted(java.util.Comparator.comparing(UUID::toString)).toList();
        java.util.Map<UUID,Price> prices=new java.util.HashMap<>();
        java.util.Map<UUID,BigDecimal> stockAfter=new java.util.HashMap<>();
        for(UUID variantId:variantIds) {
            Price p=jdbc.query("SELECT v.selling_price,v.batch_tracked,v.serial_tracked FROM inventory_variants v JOIN inventory_products p ON p.id=v.product_id AND p.business_id=v.business_id WHERE v.id=? AND v.business_id=? AND p.active=TRUE",(rs,n)->new Price(rs.getBigDecimal(1),rs.getBoolean(2),rs.getBoolean(3)),variantId.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"A selected product is unavailable"));
            BigDecimal stock=jdbc.query("SELECT quantity FROM branch_stock WHERE business_id=? AND branch_id=? AND variant_id=? FOR UPDATE",(rs,n)->rs.getBigDecimal(1),businessId.toString(),input.branchId().toString(),variantId.toString()).stream().findFirst().orElse(BigDecimal.ZERO);
            if(stock.compareTo(quantities.get(variantId))<0) throw new ResponseStatusException(HttpStatus.CONFLICT,"Insufficient stock for one or more products");
            if(p.batchTracked()){
                BigDecimal batches=jdbc.queryForObject("SELECT COALESCE(SUM(ib.quantity),0) FROM inventory_batches ib WHERE ib.business_id=? AND ib.branch_id=? AND ib.variant_id=? AND ib.expiry_date>=CURRENT_DATE AND NOT EXISTS(SELECT 1 FROM inventory_recalls r WHERE r.business_id=ib.business_id AND r.variant_id=ib.variant_id AND r.tracking_type='BATCH' AND r.tracking_code=ib.batch_number AND r.status='ACTIVE' AND (r.branch_id IS NULL OR r.branch_id=ib.branch_id))",BigDecimal.class,businessId.toString(),input.branchId().toString(),variantId.toString());
                if(batches.compareTo(quantities.get(variantId))<0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Insufficient unexpired batch stock for one or more products");
            }
            if(p.serialTracked()){
                if(quantities.get(variantId).stripTrailingZeros().scale()>0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Serialized products must be ordered in whole units");
                int serials=jdbc.queryForObject("SELECT COUNT(*) FROM inventory_serials s WHERE s.business_id=? AND s.branch_id=? AND s.variant_id=? AND s.status='IN_STOCK' AND NOT EXISTS(SELECT 1 FROM inventory_recalls r WHERE r.business_id=s.business_id AND r.variant_id=s.variant_id AND r.tracking_type='SERIAL' AND r.tracking_code=s.serial_number AND r.status='ACTIVE' AND (r.branch_id IS NULL OR r.branch_id=s.branch_id))",Integer.class,businessId.toString(),input.branchId().toString(),variantId.toString());
                if(BigDecimal.valueOf(serials).compareTo(quantities.get(variantId))<0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Insufficient serialized stock for one or more products");
            }
            prices.put(variantId,p); stockAfter.put(variantId,stock.subtract(quantities.get(variantId)));
            total=total.add(p.price().multiply(quantities.get(variantId)));
        }
        total=total.add(shippingFee).setScale(2,java.math.RoundingMode.HALF_UP);
        BigDecimal merchandiseTotal=total.subtract(shippingFee);
        jdbc.update("INSERT INTO customer_orders(id,business_id,branch_id,customer_id,order_number,status,total,subtotal,shipping_fee,delivery_method,delivery_address,created_by,created_at,storefront_token) VALUES(?,?,?,?,?,'OPEN',?,?,?,?,?,NULL,CURRENT_TIMESTAMP(6),?)",orderId.toString(),businessId.toString(),input.branchId().toString(),customerId.toString(),number,total,merchandiseTotal,shippingFee,input.deliveryMethod(),address,tracking.toString());
        BigDecimal lineTotalsAllocated=BigDecimal.ZERO;
        for(int lineIndex=0;lineIndex<variantIds.size();lineIndex++) {
            UUID variantId=variantIds.get(lineIndex);
            BigDecimal quantity=quantities.get(variantId), after=stockAfter.get(variantId);
            int changed=jdbc.update("UPDATE branch_stock SET quantity=? WHERE business_id=? AND branch_id=? AND variant_id=? AND quantity>=?",after,businessId.toString(),input.branchId().toString(),variantId.toString(),quantity);
            if(changed!=1) throw new ResponseStatusException(HttpStatus.CONFLICT,"Stock changed while placing the order; try again");
            jdbc.update("INSERT INTO stock_movements(id,business_id,branch_id,variant_id,movement_type,quantity_delta,quantity_after,reason,created_by) VALUES(?,?,?,?,'ONLINE_ORDER',?,?,?,NULL)",UUID.randomUUID().toString(),businessId.toString(),input.branchId().toString(),variantId.toString(),quantity.negate(),after,"Online order "+number);
            BigDecimal lineTotal=lineIndex==variantIds.size()-1?merchandiseTotal.subtract(lineTotalsAllocated):prices.get(variantId).price().multiply(quantity).setScale(2,java.math.RoundingMode.HALF_UP);
            lineTotalsAllocated=lineTotalsAllocated.add(lineTotal);
            jdbc.update("INSERT INTO customer_order_items(id,order_id,business_id,variant_id,quantity,unit_price,line_total) VALUES(?,?,?,?,?,?,?)",UUID.randomUUID().toString(),orderId.toString(),businessId.toString(),variantId.toString(),quantity,prices.get(variantId).price(),lineTotal);
        }
        notifications.publish(businessId,input.branchId(),"STAFF","NEW_ONLINE_ORDER","New online order",number+" · "+customerName,orderId);
        return new StoreOrder(number,tracking,"OPEN",total,input.deliveryMethod(),shippingFee,"Cash on delivery / staff confirmation");
    }

    @GetMapping("/{businessId}/orders/{trackingToken}")
    public StoreOrder status(@PathVariable UUID businessId,@PathVariable UUID trackingToken) {
        enabled(businessId);
        return jdbc.query("SELECT order_number,storefront_token,status,total,delivery_method,shipping_fee FROM customer_orders WHERE business_id=? AND storefront_token=?",(rs,n)->new StoreOrder(rs.getString(1),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getBigDecimal(4),rs.getString(5),rs.getBigDecimal(6),"Contact the store for payment or delivery updates"),businessId.toString(),trackingToken.toString()).stream().findFirst().orElseThrow(()->notFound());
    }

    @GetMapping("/{businessId}/delivery-settings")
    public DeliverySettings deliverySettingsView(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId){
        Integer owners=jdbc.queryForObject("SELECT COUNT(*) FROM business_memberships WHERE business_id=? AND user_id=? AND role='OWNER'",Integer.class,businessId.toString(),jwt.getSubject());
        if(owners==0)throw notFound();
        return deliverySettings(businessId);
    }

    @PutMapping("/{businessId}/delivery-settings")
    public DeliverySettings updateDeliverySettings(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@Valid @RequestBody DeliverySettingsInput input){
        Integer owners=jdbc.queryForObject("SELECT COUNT(*) FROM business_memberships WHERE business_id=? AND user_id=? AND role='OWNER'",Integer.class,businessId.toString(),jwt.getSubject());
        if(owners==0)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only the business owner can configure storefront delivery");
        if(!input.pickupEnabled()&&!input.deliveryEnabled())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enable pickup, delivery, or both");
        jdbc.update("INSERT INTO storefront_delivery_settings(business_id,pickup_enabled,delivery_enabled,delivery_fee,delivery_instructions) VALUES(?,?,?,?,?) ON DUPLICATE KEY UPDATE pickup_enabled=VALUES(pickup_enabled),delivery_enabled=VALUES(delivery_enabled),delivery_fee=VALUES(delivery_fee),delivery_instructions=VALUES(delivery_instructions)",businessId.toString(),input.pickupEnabled(),input.deliveryEnabled(),input.deliveryFee(),blank(input.instructions()));
        return deliverySettings(businessId);
    }

    @PutMapping("/{businessId}/enabled")
    public boolean enabled(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@RequestBody Enabled input) {
        Integer owners=jdbc.queryForObject("SELECT COUNT(*) FROM business_memberships WHERE business_id=? AND user_id=? AND role='OWNER'",Integer.class,businessId.toString(),jwt.getSubject());
        if(owners==0) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only the business owner can change storefront availability");
        jdbc.update("UPDATE businesses SET storefront_enabled=? WHERE id=?",input.enabled(),businessId.toString());
        return input.enabled();
    }
    @GetMapping("/{businessId}/enabled")
    public boolean enabledStatus(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId) {
        Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM business_memberships WHERE business_id=? AND user_id=? AND role='OWNER'",Integer.class,businessId.toString(),jwt.getSubject());
        if(count==0) throw notFound();
        return jdbc.queryForObject("SELECT storefront_enabled FROM businesses WHERE id=?",Boolean.class,businessId.toString());
    }
    private void enabled(UUID id){if(jdbc.queryForObject("SELECT COUNT(*) FROM businesses WHERE id=? AND storefront_enabled=TRUE",Integer.class,id.toString())==0)throw notFound();}
    private DeliverySettings deliverySettings(UUID id){return jdbc.query("SELECT pickup_enabled,delivery_enabled,delivery_fee,COALESCE(delivery_instructions,'') FROM storefront_delivery_settings WHERE business_id=?",(rs,n)->new DeliverySettings(rs.getBoolean(1),rs.getBoolean(2),rs.getBigDecimal(3),rs.getString(4)),id.toString()).stream().findFirst().orElse(new DeliverySettings(true,false,BigDecimal.ZERO,""));}
    private ResponseStatusException notFound(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Storefront or order not found");}
    private String blank(String s){return s==null||s.isBlank()?null:s.trim();}
    public record Storefront(UUID businessId,String name,String logoUrl,String currency,String email,String phone,List<StoreBranch> branches,List<StoreProduct> products,boolean pickupEnabled,boolean deliveryEnabled,BigDecimal deliveryFee,String deliveryInstructions){}
    public record StoreBranch(UUID id,String name){}
    public record StoreProduct(UUID productId,UUID variantId,String name,String description,String imageUrl,String variant,String sku,BigDecimal price,String color,String size,String unit,BigDecimal available){}
    public record Checkout(@NotNull UUID branchId,@NotBlank @Size(max=160) String name,@Email @Size(max=254) String email,@Size(max=40) String phone,@NotBlank String deliveryMethod,@Size(max=500) String deliveryAddress,@Size(min=1,max=100) List<@Valid CheckoutLine> lines){}
    public record CheckoutLine(@NotNull UUID variantId,@NotNull @DecimalMin("0.001") BigDecimal quantity){}
    public record StoreOrder(String orderNumber,UUID trackingToken,String status,BigDecimal total,String deliveryMethod,BigDecimal shippingFee,String message){}
    public record DeliverySettings(boolean pickupEnabled,boolean deliveryEnabled,BigDecimal deliveryFee,String instructions){}
    public record DeliverySettingsInput(boolean pickupEnabled,boolean deliveryEnabled,@NotNull @DecimalMin("0") BigDecimal deliveryFee,@Size(max=500) String instructions){}
    public record Enabled(boolean enabled){}
    private record Price(BigDecimal price,boolean batchTracked,boolean serialTracked){}
    private record Account(String name,String email){}
}
