package com.dycommerce.reports;

import com.dycommerce.notifications.BusinessNotificationService;
import com.dycommerce.business.BusinessPermissionService;
import com.dycommerce.audit.BusinessActivityService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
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
import tools.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api/businesses/{businessId}/expenses")
public class ExpensesController {
    private final JdbcTemplate jdbc;
    private final BusinessNotificationService notifications;
    private final ObjectMapper mapper;
    private final BusinessPermissionService permissions;
    private final BusinessActivityService activity;

    public ExpensesController(JdbcTemplate jdbc, BusinessNotificationService notifications, ObjectMapper mapper, BusinessPermissionService permissions, BusinessActivityService activity) {
        this.jdbc = jdbc;
        this.notifications = notifications;
        this.mapper = mapper;
        this.permissions = permissions;
        this.activity = activity;
    }

    @GetMapping
    public List<ExpenseView> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                                  @RequestParam LocalDate from, @RequestParam LocalDate to,
                                  @RequestParam(required = false) UUID branchId) {
        ExpenseScope scope = scope(jwt, businessId, branchId);
        validateRange(from, to);
        String branchFilter = scope.branchId() == null ? "" : " AND e.branch_id=?";
        Object[] args = scope.branchId() == null
                ? new Object[]{businessId.toString(), from, to}
                : new Object[]{businessId.toString(), from, to, scope.branchId().toString()};
        return jdbc.query("SELECT e.id,e.branch_id,b.name,e.category,e.description,e.amount,e.payment_method,e.external_reference,e.spent_on,e.recorded_by,e.created_at,e.status FROM business_expenses e JOIN business_branches b ON b.id=e.branch_id AND b.business_id=e.business_id WHERE e.business_id=? AND e.status='ACTIVE' AND e.spent_on>=? AND e.spent_on<=?" + branchFilter + " ORDER BY e.spent_on DESC,e.created_at DESC LIMIT 250",
                (rs,n)->new ExpenseView(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getString(5),rs.getBigDecimal(6),rs.getString(7),rs.getString(8),rs.getDate(9).toLocalDate(),UUID.fromString(rs.getString(10)),rs.getTimestamp(11).toInstant(),rs.getString(12)),args);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ExpenseView create(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID businessId,
                              @Valid @RequestBody ExpenseInput input) {
        UUID userId = UUID.fromString(jwt.getSubject());
        scope(jwt, businessId, input.branchId());
        validateExpenseDate(input.spentOn());
        UUID id = UUID.randomUUID();
        String reference = blankToNull(input.reference());
        jdbc.update("INSERT INTO business_expenses(id,business_id,branch_id,category,description,amount,payment_method,external_reference,spent_on,recorded_by) VALUES(?,?,?,?,?,?,?,?,?,?)",
                id.toString(),businessId.toString(),input.branchId().toString(),input.category().trim(),input.description().trim(),input.amount(),input.paymentMethod(),reference,input.spentOn(),userId.toString());
        jdbc.update("INSERT INTO business_payments(id,business_id,branch_id,payment_type,payment_method,amount,reference_id,recorded_by,external_reference) VALUES(?,?,?,'EXPENSE',?,?,?,?,?)",
                UUID.randomUUID().toString(),businessId.toString(),input.branchId().toString(),input.paymentMethod(),input.amount(),id.toString(),userId.toString(),reference);
        notifications.publish(businessId,input.branchId(),"EXPENSE","EXPENSE_RECORDED","Expense recorded",input.category().trim()+" - "+input.amount().toPlainString(),id);
        activity.record(businessId,userId,"EXPENSE_RECORDED","EXPENSE",id,"Recorded "+input.category().trim()+" expense of "+input.amount().toPlainString());
        return getExpense(businessId,id);
    }

    @PutMapping("/{expenseId}")
    @Transactional
    public ExpenseView correct(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable UUID expenseId,
                               @Valid @RequestBody ExpenseCorrection input) {
        UUID actor=UUID.fromString(jwt.getSubject());
        ExpenseRow old=expenseRow(businessId,expenseId,true);
        scope(jwt,businessId,old.branchId());
        if(!"ACTIVE".equals(old.status()))throw new ResponseStatusException(HttpStatus.CONFLICT,"A voided expense cannot be corrected");
        if(input.spentOn().isAfter(LocalDate.now()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Expense date cannot be in the future");
        if(!old.branchId().equals(input.branchId()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"An expense correction cannot move the entry to another branch");
        Map<String,Object> before=values(old.category(),old.description(),old.amount(),old.paymentMethod(),old.reference(),old.spentOn());
        String reference=blankToNull(input.reference());
        jdbc.update("UPDATE business_expenses SET category=?,description=?,amount=?,payment_method=?,external_reference=?,spent_on=? WHERE id=? AND business_id=? AND status='ACTIVE'",
                input.category().trim(),input.description().trim(),input.amount(),input.paymentMethod(),reference,input.spentOn(),expenseId.toString(),businessId.toString());
        jdbc.update("UPDATE business_payments SET payment_method=?,amount=?,external_reference=? WHERE business_id=? AND payment_type='EXPENSE' AND reference_id=?",
                input.paymentMethod(),input.amount(),reference,businessId.toString(),expenseId.toString());
        ExpenseRow updated=expenseRow(businessId,expenseId,false);
        saveEvent(businessId,expenseId,actor,"CORRECTED",input.reason().trim(),before,values(updated.category(),updated.description(),updated.amount(),updated.paymentMethod(),updated.reference(),updated.spentOn()));
        activity.record(businessId,actor,"EXPENSE_CORRECTED","EXPENSE",expenseId,"Corrected expense: "+input.reason().trim());
        notifications.publish(businessId,old.branchId(),"EXPENSE","EXPENSE_CORRECTED","Expense corrected",input.reason().trim(),expenseId);
        return getExpense(businessId,expenseId);
    }

    @PostMapping("/{expenseId}/void")
    @Transactional
    public ExpenseView voidExpense(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable UUID expenseId,
                                   @Valid @RequestBody VoidInput input) {
        UUID actor=UUID.fromString(jwt.getSubject());
        ExpenseRow expense=expenseRow(businessId,expenseId,true);
        scope(jwt,businessId,expense.branchId());
        if(!"ACTIVE".equals(expense.status()))throw new ResponseStatusException(HttpStatus.CONFLICT,"This expense has already been voided");
        jdbc.update("UPDATE business_expenses SET status='VOIDED',voided_by=?,voided_at=CURRENT_TIMESTAMP(6),void_reason=? WHERE id=? AND business_id=? AND status='ACTIVE'",actor.toString(),input.reason().trim(),expenseId.toString(),businessId.toString());
        jdbc.update("INSERT INTO business_payments(id,business_id,branch_id,payment_type,payment_method,amount,reference_id,recorded_by,external_reference) VALUES(?,?,?,'EXPENSE_VOID',?,?,?,?,?)",
                UUID.randomUUID().toString(),businessId.toString(),expense.branchId().toString(),expense.paymentMethod(),expense.amount(),expenseId.toString(),actor.toString(),"Void: "+input.reason().trim());
        saveEvent(businessId,expenseId,actor,"VOIDED",input.reason().trim(),values(expense.category(),expense.description(),expense.amount(),expense.paymentMethod(),expense.reference(),expense.spentOn()),null);
        activity.record(businessId,actor,"EXPENSE_VOIDED","EXPENSE",expenseId,"Voided expense: "+input.reason().trim());
        notifications.publish(businessId,expense.branchId(),"EXPENSE","EXPENSE_VOIDED","Expense voided",input.reason().trim(),expenseId);
        return getExpense(businessId,expenseId);
    }

    @GetMapping("/{expenseId}/events")
    public List<ExpenseEventView> events(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@PathVariable UUID expenseId) {
        ExpenseRow expense=expenseRow(businessId,expenseId,false);
        scope(jwt,businessId,expense.branchId());
        return jdbc.query("SELECT id,actor_user_id,event_type,reason,old_values,new_values,created_at FROM business_expense_events WHERE business_id=? AND expense_id=? ORDER BY created_at DESC",
                (rs,n)->new ExpenseEventView(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6),rs.getTimestamp(7).toInstant()),businessId.toString(),expenseId.toString());
    }

    private ExpenseView getExpense(UUID businessId,UUID id) {
        return jdbc.query("SELECT e.id,e.branch_id,b.name,e.category,e.description,e.amount,e.payment_method,e.external_reference,e.spent_on,e.recorded_by,e.created_at,e.status FROM business_expenses e JOIN business_branches b ON b.id=e.branch_id AND b.business_id=e.business_id WHERE e.id=? AND e.business_id=?",
                (rs,n)->new ExpenseView(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getString(5),rs.getBigDecimal(6),rs.getString(7),rs.getString(8),rs.getDate(9).toLocalDate(),UUID.fromString(rs.getString(10)),rs.getTimestamp(11).toInstant(),rs.getString(12)),id.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound());
    }

    private ExpenseRow expenseRow(UUID businessId,UUID id,boolean lock) {
        return jdbc.query("SELECT id,branch_id,category,description,amount,payment_method,external_reference,spent_on,status FROM business_expenses WHERE id=? AND business_id=?"+(lock?" FOR UPDATE":""),
                (rs,n)->new ExpenseRow(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getBigDecimal(5),rs.getString(6),rs.getString(7),rs.getDate(8).toLocalDate(),rs.getString(9)),id.toString(),businessId.toString()).stream().findFirst().orElseThrow(()->notFound());
    }

    private void saveEvent(UUID business,UUID expense,UUID actor,String type,String reason,Map<String,Object> oldValues,Map<String,Object> newValues) {
        try { jdbc.update("INSERT INTO business_expense_events(id,business_id,expense_id,actor_user_id,event_type,reason,old_values,new_values) VALUES(?,?,?,?,?,?,?,?)",
                UUID.randomUUID().toString(),business.toString(),expense.toString(),actor.toString(),type,reason,oldValues==null?null:mapper.writeValueAsString(oldValues),newValues==null?null:mapper.writeValueAsString(newValues)); }
        catch(Exception ex){throw new IllegalStateException("Expense audit entry could not be recorded",ex);}
    }

    private Map<String,Object> values(String category,String description,BigDecimal amount,String method,String reference,LocalDate date) {
        Map<String,Object> result=new LinkedHashMap<>();result.put("category",category);result.put("description",description);result.put("amount",amount);result.put("paymentMethod",method);result.put("reference",reference);result.put("spentOn",date.toString());return result;
    }

    private ExpenseScope scope(Jwt jwt,UUID businessId,UUID requestedBranch) {
        String role=jdbc.query("SELECT role FROM business_memberships WHERE business_id=? AND user_id=?",(rs,n)->rs.getString(1),businessId.toString(),jwt.getSubject()).stream().findFirst().orElseThrow(()->notFound());
        permissions.require(UUID.fromString(jwt.getSubject()),businessId,"MANAGE_EXPENSES");
        if(requestedBranch==null&& !"OWNER".equals(role))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose an assigned branch for expense reporting");
        if(requestedBranch!=null){Integer branch=jdbc.queryForObject("SELECT COUNT(*) FROM business_branches WHERE business_id=? AND id=?",Integer.class,businessId.toString(),requestedBranch.toString());if(branch==0)throw notFound();if(!"OWNER".equals(role)&&jdbc.queryForObject("SELECT COUNT(*) FROM business_membership_branches WHERE business_id=? AND branch_id=? AND user_id=?",Integer.class,businessId.toString(),requestedBranch.toString(),jwt.getSubject())==0)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Branch access denied");}
        return new ExpenseScope("OWNER".equals(role)?requestedBranch:null);
    }

    private void validateRange(LocalDate from,LocalDate to){if(to.isBefore(from)||to.isAfter(LocalDate.now())||from.isBefore(to.minusDays(365)))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a valid expense report range within the last year");}
    private void validateExpenseDate(LocalDate date){if(date.isAfter(LocalDate.now()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Expense date cannot be in the future");}
    private String blankToNull(String value){return value==null||value.isBlank()?null:value.trim();}
    private ResponseStatusException notFound(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Expense not found");}

    private record ExpenseScope(UUID branchId){}
    private record ExpenseRow(UUID id,UUID branchId,String category,String description,BigDecimal amount,String paymentMethod,String reference,LocalDate spentOn,String status){}
    public record ExpenseInput(@NotNull UUID branchId,@NotBlank @Size(max=80) String category,@NotBlank @Size(max=250) String description,@NotNull @DecimalMin("0.01") @Digits(integer=13,fraction=2) BigDecimal amount,@NotBlank @Pattern(regexp="^(CASH|MPESA|BANK|CARD|OTHER)$") String paymentMethod,@Size(max=120) String reference,@NotNull LocalDate spentOn){}
    public record ExpenseCorrection(@NotNull UUID branchId,@NotBlank @Size(max=80) String category,@NotBlank @Size(max=250) String description,@NotNull @DecimalMin("0.01") @Digits(integer=13,fraction=2) BigDecimal amount,@NotBlank @Pattern(regexp="^(CASH|MPESA|BANK|CARD|OTHER)$") String paymentMethod,@Size(max=120) String reference,@NotNull LocalDate spentOn,@NotBlank @Size(max=250) String reason){}
    public record VoidInput(@NotBlank @Size(max=250) String reason){}
    public record ExpenseView(UUID id,UUID branchId,String branchName,String category,String description,BigDecimal amount,String paymentMethod,String reference,LocalDate spentOn,UUID recordedBy,Instant createdAt,String status){}
    public record ExpenseEventView(UUID id,UUID actorUserId,String eventType,String reason,String oldValues,String newValues,Instant createdAt){}
}
