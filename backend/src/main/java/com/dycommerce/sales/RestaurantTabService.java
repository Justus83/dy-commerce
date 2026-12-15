package com.dycommerce.sales;

import com.dycommerce.business.BusinessPermissionService;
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
public class RestaurantTabService {
    private final JdbcTemplate jdbc;
    private final BusinessPermissionService permissions;
    public RestaurantTabService(JdbcTemplate jdbc,BusinessPermissionService permissions){this.jdbc=jdbc;this.permissions=permissions;}

    public List<Tab> list(UUID user,UUID business,UUID branch){requireBranch(user,business,branch);return jdbc.query("SELECT t.id,t.table_id,rt.table_name,t.opened_at FROM restaurant_tabs t JOIN restaurant_tables rt ON rt.id=t.table_id WHERE t.business_id=? AND t.branch_id=? AND t.status='OPEN' ORDER BY t.opened_at",(rs,n)->{UUID id=UUID.fromString(rs.getString(1));return new Tab(id,UUID.fromString(rs.getString(2)),rs.getString(3),rs.getTimestamp(4).toInstant(),items(id));},business.toString(),branch.toString());}

        @Transactional
    public Tab addItems(UUID user,UUID business,UUID branch,UUID table,List<NewItem> lines){
        requireBranch(user,business,branch);permissions.require(user,business,"CREATE_SALES");restaurantOnly(business);if(lines==null||lines.isEmpty())throw bad("Add at least one item to the table tab");
        if(jdbc.queryForObject("SELECT COUNT(*) FROM restaurant_tables WHERE id=? AND business_id=? AND branch_id=? AND active=TRUE",Integer.class,table.toString(),business.toString(),branch.toString())==0)throw missing("Restaurant table not found");
        jdbc.queryForObject("SELECT id FROM restaurant_tables WHERE id=? AND business_id=? FOR UPDATE",String.class,table.toString(),business.toString());
        UUID tab=jdbc.query("SELECT id FROM restaurant_tabs WHERE business_id=? AND branch_id=? AND table_id=? AND status='OPEN' FOR UPDATE",(rs,n)->UUID.fromString(rs.getString(1)),business.toString(),branch.toString(),table.toString()).stream().findFirst().orElseGet(()->{UUID id=UUID.randomUUID();jdbc.update("INSERT INTO restaurant_tabs(id,business_id,branch_id,table_id,opened_by) VALUES(?,?,?,?,?)",id.toString(),business.toString(),branch.toString(),table.toString(),user.toString());return id;});
        for(NewItem item:lines){
            if(item.variantId()==null||item.quantity()==null||item.quantity().signum()<=0)throw bad("Each item needs a positive quantity");
            ItemProduct product=jdbc.query("SELECT v.id,v.sku,v.name,p.name,v.selling_price,v.batch_tracked,v.serial_tracked FROM inventory_variants v JOIN inventory_products p ON p.id=v.product_id AND p.business_id=v.business_id WHERE v.id=? AND v.business_id=? AND p.active=TRUE",(rs,n)->new ItemProduct(UUID.fromString(rs.getString(1)),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBigDecimal(5),rs.getBoolean(6),rs.getBoolean(7)),item.variantId().toString(),business.toString()).stream().findFirst().orElseThrow(()->missing("Product not found"));
            if(product.batchTracked()||product.serialTracked())throw bad("Tracked items must be handled through POS, not a restaurant table tab");
            BigDecimal before=jdbc.query("SELECT quantity FROM branch_stock WHERE business_id=? AND branch_id=? AND variant_id=? FOR UPDATE",(rs,n)->rs.getBigDecimal(1),business.toString(),branch.toString(),product.id().toString()).stream().findFirst().orElse(BigDecimal.ZERO);
            if(before.compareTo(item.quantity())<0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Not enough stock for "+product.sku()+". Available: "+before.stripTrailingZeros().toPlainString());
            BigDecimal after=before.subtract(item.quantity());jdbc.update("UPDATE branch_stock SET quantity=? WHERE business_id=? AND branch_id=? AND variant_id=?",after,business.toString(),branch.toString(),product.id().toString());
            jdbc.update("INSERT INTO stock_movements(id,business_id,branch_id,variant_id,movement_type,quantity_delta,quantity_after,reason,created_by) VALUES(?,?,?,?,'TABLE_RESERVE',?,?,?,?)",UUID.randomUUID().toString(),business.toString(),branch.toString(),product.id().toString(),item.quantity().negate(),after,"Reserved for table "+table,user.toString());
            String productName=product.name()+("Standard".equals(product.variant())?"":" Ã¢â‚¬â€ "+product.variant());
            jdbc.update("INSERT INTO restaurant_tab_items(id,tab_id,variant_id,product_name,sku,quantity,unit_price,kitchen_note) VALUES(?,?,?,?,?,?,?,?)",UUID.randomUUID().toString(),tab.toString(),product.id().toString(),productName,product.sku(),item.quantity(),product.price(),note(item.kitchenNote()));
        }
        return list(user,business,branch).stream().filter(t->t.id().equals(tab)).findFirst().orElseThrow();
    }

    @Transactional
    public Tab addItemsAndSend(UUID user,UUID business,UUID branch,UUID table,List<NewItem> lines){Tab tab=addItems(user,business,branch,table,lines);send(user,business,branch,tab.id());return list(user,business,branch).stream().filter(t->t.id().equals(tab.id())).findFirst().orElseThrow();}

    @Transactional
    public List<KitchenTicket> send(UUID user,UUID business,UUID branch,UUID tab){
        requireBranch(user,business,branch);permissions.require(user,business,"CREATE_SALES");requireOpenTab(business,branch,tab);
        List<Item> unsent=jdbc.query("SELECT id,product_name,sku,quantity,kitchen_note FROM restaurant_tab_items WHERE tab_id=? AND sent_at IS NULL FOR UPDATE",(rs,n)->new Item(rs.getString(1),rs.getString(2),rs.getString(3),rs.getBigDecimal(4),rs.getString(5)),tab.toString());
        if(unsent.isEmpty())throw new ResponseStatusException(HttpStatus.CONFLICT,"No new items are waiting to be sent");
        UUID ticket=UUID.randomUUID();jdbc.update("INSERT INTO restaurant_tab_kitchen_tickets(id,tab_id,status) VALUES(?,?,'PENDING')",ticket.toString(),tab.toString());
        for(Item item:unsent){jdbc.update("INSERT INTO restaurant_tab_kitchen_items(id,ticket_id,product_name,sku,quantity,kitchen_note) VALUES(?,?,?,?,?,?)",UUID.randomUUID().toString(),ticket.toString(),item.name(),item.sku(),item.quantity(),item.note());jdbc.update("UPDATE restaurant_tab_items SET sent_at=? WHERE id=?",Timestamp.from(Instant.now()),item.id());}
        return kitchen(user,business,branch);
    }

    public List<KitchenTicket> kitchen(UUID user,UUID business,UUID branch){requireBranch(user,business,branch);return jdbc.query("SELECT kt.id,kt.tab_id,rt.table_name,kt.status,kt.created_at,GROUP_CONCAT(CONCAT(ki.quantity,' Ãƒâ€” ',ki.product_name,IF(ki.kitchen_note IS NULL OR ki.kitchen_note='','',CONCAT(' (',ki.kitchen_note,')'))) ORDER BY ki.product_name SEPARATOR ', ') items FROM restaurant_tab_kitchen_tickets kt JOIN restaurant_tabs t ON t.id=kt.tab_id JOIN restaurant_tables rt ON rt.id=t.table_id JOIN restaurant_tab_kitchen_items ki ON ki.ticket_id=kt.id WHERE t.business_id=? AND t.branch_id=? AND kt.status NOT IN ('SERVED','CANCELLED') GROUP BY kt.id,kt.tab_id,rt.table_name,kt.status,kt.created_at ORDER BY FIELD(kt.status,'PENDING','PREPARING','READY'),kt.created_at",(rs,n)->new KitchenTicket(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getString(5),rs.getTimestamp(6).toInstant()),business.toString(),branch.toString());}

    @Transactional
    public KitchenTicket updateKitchen(UUID user,UUID business,UUID branch,UUID ticket,String next){requireBranch(user,business,branch);permissions.require(user,business,"CREATE_SALES");String status=next.toUpperCase(java.util.Locale.ROOT);List<String> found=jdbc.query("SELECT status FROM restaurant_tab_kitchen_tickets kt JOIN restaurant_tabs t ON t.id=kt.tab_id WHERE kt.id=? AND t.business_id=? AND t.branch_id=? FOR UPDATE",(rs,n)->rs.getString(1),ticket.toString(),business.toString(),branch.toString());if(found.isEmpty())throw missing("Kitchen ticket not found");String current=found.getFirst();boolean valid=("PENDING".equals(current)&&"PREPARING".equals(status))||("PREPARING".equals(current)&&"READY".equals(status))||("READY".equals(current)&&"SERVED".equals(status));if(!valid)throw new ResponseStatusException(HttpStatus.CONFLICT,"That kitchen ticket status change is not allowed");jdbc.update("UPDATE restaurant_tab_kitchen_tickets SET status=?,updated_at=CURRENT_TIMESTAMP(6) WHERE id=?",status,ticket.toString());return kitchen(user,business,branch).stream().filter(k->k.id().equals(ticket)).findFirst().orElseThrow(()->missing("Kitchen ticket not found"));}

    @Transactional
    public void cancel(UUID user,UUID business,UUID branch,UUID tab){requireBranch(user,business,branch);permissions.require(user,business,"MANAGE_ORDERS");requireOpenTab(business,branch,tab);if(jdbc.queryForObject("SELECT COUNT(*) FROM restaurant_tab_kitchen_tickets WHERE tab_id=? AND status<>'PENDING'",Integer.class,tab.toString())>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"A tab cannot be cancelled after the kitchen starts preparing it");for(Item item:jdbc.query("SELECT variant_id,quantity,product_name FROM restaurant_tab_items WHERE tab_id=? FOR UPDATE",(rs,n)->new Item(rs.getString(1),rs.getString(3),null,rs.getBigDecimal(2),null),tab.toString())){String variant=item.id();BigDecimal before=jdbc.queryForObject("SELECT quantity FROM branch_stock WHERE business_id=? AND branch_id=? AND variant_id=? FOR UPDATE",BigDecimal.class,business.toString(),branch.toString(),variant);BigDecimal after=before.add(item.quantity());jdbc.update("UPDATE branch_stock SET quantity=? WHERE business_id=? AND branch_id=? AND variant_id=?",after,business.toString(),branch.toString(),variant);jdbc.update("INSERT INTO stock_movements(id,business_id,branch_id,variant_id,movement_type,quantity_delta,quantity_after,reason,created_by) VALUES(?,?,?,?,'TABLE_RELEASE',?,?,?,?)",UUID.randomUUID().toString(),business.toString(),branch.toString(),variant,item.quantity(),after,"Released cancelled restaurant tab",user.toString());}jdbc.update("UPDATE restaurant_tabs SET status='CANCELLED',closed_at=CURRENT_TIMESTAMP(6) WHERE id=?",tab.toString());jdbc.update("UPDATE restaurant_tab_kitchen_tickets SET status='CANCELLED',updated_at=CURRENT_TIMESTAMP(6) WHERE tab_id=? AND status='PENDING'",tab.toString());}

    private List<TabItem> items(UUID tab){return jdbc.query("SELECT id,variant_id,product_name,sku,quantity,unit_price,kitchen_note,sent_at FROM restaurant_tab_items WHERE tab_id=? ORDER BY created_at,id",(rs,n)->new TabItem(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getBigDecimal(5),rs.getBigDecimal(6),rs.getString(7),rs.getTimestamp(8)==null?null:rs.getTimestamp(8).toInstant()),tab.toString());}
    private String requireBranch(UUID user,UUID business,UUID branch){String role=jdbc.query("SELECT role FROM business_memberships WHERE user_id=? AND business_id=?",(rs,n)->rs.getString(1),user.toString(),business.toString()).stream().findFirst().orElseThrow(()->missing("Business not found"));int count="OWNER".equals(role)?jdbc.queryForObject("SELECT COUNT(*) FROM business_branches WHERE id=? AND business_id=?",Integer.class,branch.toString(),business.toString()):jdbc.queryForObject("SELECT COUNT(*) FROM business_membership_branches WHERE user_id=? AND business_id=? AND branch_id=?",Integer.class,user.toString(),business.toString(),branch.toString());if(count==0)throw missing("Branch not found");return role;}
    private void restaurantOnly(UUID business){if(!"RESTAURANT".equals(jdbc.queryForObject("SELECT business_type FROM businesses WHERE id=?",String.class,business.toString())))throw bad("Table tabs require a restaurant business");}
    private void requireOpenTab(UUID business,UUID branch,UUID tab){if(jdbc.query("SELECT id FROM restaurant_tabs WHERE id=? AND business_id=? AND branch_id=? AND status='OPEN' FOR UPDATE",(rs,n)->rs.getString(1),tab.toString(),business.toString(),branch.toString()).isEmpty())throw missing("Open table tab not found");}
    private String note(String value){if(value==null||value.isBlank())return null;if(value.trim().length()>300)throw bad("Kitchen note is limited to 300 characters");return value.trim();}
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}private ResponseStatusException missing(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m);}
    public record NewItem(UUID variantId,BigDecimal quantity,String kitchenNote){}public record TabItem(UUID id,UUID variantId,String productName,String sku,BigDecimal quantity,BigDecimal unitPrice,String kitchenNote,Instant sentAt){}public record Tab(UUID id,UUID tableId,String tableName,Instant openedAt,List<TabItem> items){}public record KitchenTicket(UUID id,UUID tabId,String tableName,String status,String items,Instant createdAt){}
    private record Item(String id,String name,String sku,BigDecimal quantity,String note){}private record ItemProduct(UUID id,String sku,String variant,String name,BigDecimal price,boolean batchTracked,boolean serialTracked){}
}

