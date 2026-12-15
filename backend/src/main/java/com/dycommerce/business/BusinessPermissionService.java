package com.dycommerce.business;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BusinessPermissionService {
    public static final List<String> PERMISSIONS = List.of("CREATE_SALES", "APPLY_DISCOUNTS", "MANAGE_INVENTORY", "MANAGE_ORDERS", "MANAGE_PAYMENTS", "MANAGE_WORKFLOWS", "MANAGE_EXPENSES", "MANAGE_MESSAGES", "MANAGE_CUSTOM_TABLES", "VIEW_REPORTS");
    private static final Set<String> MANAGER_PERMISSIONS = Set.of("APPLY_DISCOUNTS", "MANAGE_INVENTORY", "MANAGE_ORDERS", "MANAGE_PAYMENTS", "MANAGE_WORKFLOWS", "MANAGE_EXPENSES", "MANAGE_MESSAGES", "VIEW_REPORTS");
    private final JdbcTemplate jdbc;

    public BusinessPermissionService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public boolean allowed(UUID userId, UUID businessId, String permission) {
        if (!PERMISSIONS.contains(permission)) throw new IllegalArgumentException("Unknown business permission: " + permission);
        String role = jdbc.query("SELECT role FROM business_memberships WHERE business_id=? AND user_id=?", (rs, n) -> rs.getString(1), businessId.toString(), userId.toString())
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Business not found"));
        Boolean override = jdbc.query("SELECT allowed FROM business_member_permission_overrides WHERE business_id=? AND user_id=? AND permission_code=?", (rs, n) -> rs.getBoolean(1), businessId.toString(), userId.toString(), permission).stream().findFirst().orElse(null);
        return override != null ? override : defaultAllowed(role, permission);
    }

    public void require(UUID userId, UUID businessId, String permission) {
        if (!allowed(userId, businessId, permission)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This member does not have permission to " + permission.toLowerCase().replace('_', ' '));
    }

    public boolean defaultAllowed(String role, String permission) {
        return switch (role) {
            case "OWNER", "ADMINISTRATOR" -> true;
            case "MANAGER" -> MANAGER_PERMISSIONS.contains(permission) || "CREATE_SALES".equals(permission);
            case "CASHIER", "SALESPERSON" -> Set.of("CREATE_SALES").contains(permission);
            default -> false;
        };
    }

    public List<PermissionView> forMember(UUID businessId, UUID memberId) {
        String role = jdbc.query("SELECT role FROM business_memberships WHERE business_id=? AND user_id=?", (rs, n) -> rs.getString(1), businessId.toString(), memberId.toString())
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Business member not found"));
        return PERMISSIONS.stream().map(code -> {
            Boolean override = jdbc.query("SELECT allowed FROM business_member_permission_overrides WHERE business_id=? AND user_id=? AND permission_code=?", (rs, n) -> rs.getBoolean(1), businessId.toString(), memberId.toString(), code).stream().findFirst().orElse(null);
            return new PermissionView(code, label(code), defaultAllowed(role, code), override == null ? defaultAllowed(role, code) : override, override != null);
        }).toList();
    }

    public record PermissionView(String code, String label, boolean roleDefault, boolean allowed, boolean customized) { }
    private String label(String code) { return switch (code) {
        case "CREATE_SALES" -> "Record POS sales";
        case "APPLY_DISCOUNTS" -> "Apply sales and order discounts";
        case "MANAGE_INVENTORY" -> "Manage products and stock";
        case "MANAGE_ORDERS" -> "Manage customer orders";
        case "MANAGE_PAYMENTS" -> "Record and reconcile payments";
        case "MANAGE_WORKFLOWS" -> "Manage business workflows and POS layout";
        case "MANAGE_EXPENSES" -> "Manage expenses";
        case "MANAGE_MESSAGES" -> "Manage customer conversations";
        case "MANAGE_CUSTOM_TABLES" -> "Create and edit business tables";
        case "VIEW_REPORTS" -> "View business reports";
        default -> code;
    }; }
}
