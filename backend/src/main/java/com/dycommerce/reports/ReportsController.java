package com.dycommerce.reports;

import com.dycommerce.business.BusinessPermissionService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/businesses/{businessId}")
public class ReportsController {
    private final JdbcTemplate jdbc;
    private final BusinessPermissionService permissions;
    public ReportsController(JdbcTemplate jdbc,BusinessPermissionService permissions){this.jdbc=jdbc;this.permissions=permissions;}

    @GetMapping("/reports/summary")
    public Summary summary(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@RequestParam LocalDate from,@RequestParam LocalDate to,@RequestParam(required=false) UUID branchId){
        Scope scope=scope(jwt,businessId,branchId); if(to.isBefore(from)||to.isAfter(LocalDate.now().plusDays(1)))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid report date range");
        String branchFilter=scope.branchId()==null?"":" AND branch_id=?";
        Object[] params=scope.branchId()==null?new Object[]{businessId.toString(),from.toString(),to.plusDays(1).toString()}:new Object[]{businessId.toString(),from.toString(),to.plusDays(1).toString(),scope.branchId().toString()};
        SummaryRow s=jdbc.query("SELECT COUNT(*),COALESCE(SUM(total),0),COALESCE(AVG(total),0) FROM sales WHERE business_id=? AND created_at>=? AND created_at<?"+branchFilter,(rs,n)->new SummaryRow(rs.getInt(1),rs.getBigDecimal(2),rs.getBigDecimal(3)),params).get(0);
        BigDecimal refunded=jdbc.queryForObject("SELECT COALESCE(SUM(refund_total),0) FROM sale_returns WHERE business_id=? AND created_at>=? AND created_at<?"+(scope.branchId()==null?"":" AND branch_id=?"),BigDecimal.class,params);
        List<TopProduct> top=jdbc.query("SELECT si.product_name,si.sku,SUM(si.quantity),SUM(si.line_total) FROM sale_items si JOIN sales s ON s.id=si.sale_id AND s.business_id=si.business_id WHERE s.business_id=? AND s.created_at>=? AND s.created_at<?"+(scope.branchId()==null?"":" AND s.branch_id=?")+" GROUP BY si.product_name,si.sku ORDER BY SUM(si.quantity) DESC LIMIT 8",(rs,n)->new TopProduct(rs.getString(1),rs.getString(2),rs.getBigDecimal(3),rs.getBigDecimal(4)),params);
        List<PaymentBreakdown> methods=jdbc.query("SELECT payment_method,COUNT(*),SUM(total) FROM sales WHERE business_id=? AND created_at>=? AND created_at<?"+(scope.branchId()==null?"":" AND branch_id=?")+" GROUP BY payment_method",(rs,n)->new PaymentBreakdown(rs.getString(1),rs.getInt(2),rs.getBigDecimal(3)),params);
        BigDecimal expenses=null;
         if(scope.expenseAccess()) expenses=jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM business_expenses WHERE business_id=? AND status='ACTIVE' AND spent_on>=? AND spent_on<=?"+(scope.branchId()==null?"":" AND branch_id=?"),BigDecimal.class,params);
        BigDecimal netAfterExpenses=expenses==null?null:s.gross().subtract(refunded).subtract(expenses);
        return new Summary(from,to,s.sales(),s.gross(),s.average(),refunded,s.gross().subtract(refunded),expenses,netAfterExpenses,top,methods);
    }

    @GetMapping("/notifications")
    public List<Notice> notifications(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId){
        Scope scope=scope(jwt,businessId,null);
        String branchClause=scope.owner()?"":" AND EXISTS (SELECT 1 FROM business_membership_branches mb WHERE mb.user_id=? AND mb.business_id=bs.business_id AND mb.branch_id=bs.branch_id)";
        Object[] p=scope.owner()?new Object[]{businessId.toString()}:new Object[]{businessId.toString(),jwt.getSubject()};
        List<Notice> stock=jdbc.query("SELECT bs.branch_id,b.name,v.id,p.name,v.name,bs.quantity,v.low_stock_level FROM branch_stock bs JOIN business_branches b ON b.id=bs.branch_id AND b.business_id=bs.business_id JOIN inventory_variants v ON v.id=bs.variant_id AND v.business_id=bs.business_id JOIN inventory_products p ON p.id=v.product_id AND p.business_id=v.business_id WHERE bs.business_id=? AND bs.quantity<=v.low_stock_level"+branchClause+" ORDER BY bs.quantity LIMIT 25",(rs,n)->new Notice("LOW_STOCK",rs.getString(4)+" · "+rs.getString(5),rs.getString(2)+": "+rs.getBigDecimal(6)+" left; threshold "+rs.getBigDecimal(7),UUID.fromString(rs.getString(3))),p);
        List<Notice> result=new java.util.ArrayList<>(stock);
        String ordersBranch=scope.owner()?"":" AND EXISTS (SELECT 1 FROM business_membership_branches mb WHERE mb.user_id=? AND mb.business_id=o.business_id AND mb.branch_id=o.branch_id)";
        Object[] orderParams=scope.owner()?new Object[]{businessId.toString()}:new Object[]{businessId.toString(),jwt.getSubject()};
        result.addAll(jdbc.query("SELECT o.id,o.order_number,o.status,c.name FROM customer_orders o JOIN customers c ON c.id=o.customer_id AND c.business_id=o.business_id WHERE o.business_id=? AND o.status IN ('OPEN','CONFIRMED','PROCESSING')"+ordersBranch+" ORDER BY o.created_at DESC LIMIT 20",(rs,n)->new Notice("ORDER",rs.getString(2),rs.getString(4)+" · "+rs.getString(3),UUID.fromString(rs.getString(1))),orderParams));
        return result;
    }

    private Scope scope(Jwt jwt,UUID businessId,UUID branchId){
        List<String> roles=jdbc.query("SELECT role FROM business_memberships WHERE business_id=? AND user_id=?",(rs,n)->rs.getString(1),businessId.toString(),jwt.getSubject());
        if(roles.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Business not found");
        permissions.require(UUID.fromString(jwt.getSubject()),businessId,"VIEW_REPORTS");
        boolean owner="OWNER".equals(roles.get(0));
        if(!owner&&branchId==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose an assigned branch for this report");
        if(branchId!=null && !owner && jdbc.queryForObject("SELECT COUNT(*) FROM business_membership_branches WHERE business_id=? AND user_id=? AND branch_id=?",Integer.class,businessId.toString(),jwt.getSubject(),branchId.toString())==0)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Branch access denied");
        if(branchId!=null && jdbc.queryForObject("SELECT COUNT(*) FROM business_branches WHERE business_id=? AND id=?",Integer.class,businessId.toString(),branchId.toString())==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Branch not found");
        return new Scope(owner,branchId,permissions.allowed(UUID.fromString(jwt.getSubject()),businessId,"MANAGE_EXPENSES"));
    }
    private record Scope(boolean owner,UUID branchId,boolean expenseAccess){}
    private record SummaryRow(int sales,BigDecimal gross,BigDecimal average){}
    public record Summary(LocalDate from,LocalDate to,int saleCount,BigDecimal grossSales,BigDecimal averageSale,BigDecimal refunds,BigDecimal netSales,BigDecimal expenses,BigDecimal netAfterExpenses,List<TopProduct> topProducts,List<PaymentBreakdown> payments){}
    public record TopProduct(String name,String sku,BigDecimal quantity,BigDecimal total){}
    public record PaymentBreakdown(String method,int transactions,BigDecimal total){}
    public record Notice(String type,String title,String detail,UUID referenceId){}
}
