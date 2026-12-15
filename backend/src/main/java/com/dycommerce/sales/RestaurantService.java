package com.dycommerce.sales;

import com.dycommerce.business.BusinessPermissionService;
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
public class RestaurantService {
    private final JdbcTemplate jdbc;
    private final BusinessPermissionService permissions;
    public RestaurantService(JdbcTemplate jdbc,BusinessPermissionService permissions) { this.jdbc = jdbc; this.permissions=permissions; }

    public List<RestaurantTable> tables(UUID userId, UUID businessId, UUID branchId) {
        requireBranch(userId, businessId, branchId);
        return jdbc.query("SELECT id, table_name, seats, active FROM restaurant_tables WHERE business_id = ? AND branch_id = ? ORDER BY table_name",
                (rs, n) -> new RestaurantTable(UUID.fromString(rs.getString("id")), rs.getString("table_name"), rs.getInt("seats"), rs.getBoolean("active")),
                businessId.toString(), branchId.toString());
    }

    @Transactional
    public RestaurantTable addTable(UUID userId, UUID businessId, UUID branchId, String name, int seats) {
        requireBranch(userId, businessId, branchId);
        permissions.require(userId,businessId,"MANAGE_WORKFLOWS");
        if (!"RESTAURANT".equals(jdbc.queryForObject("SELECT business_type FROM businesses WHERE id = ?", String.class, businessId.toString())))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tables can only be added to restaurant businesses");
        UUID id = UUID.randomUUID();
        try { jdbc.update("INSERT INTO restaurant_tables (id, business_id, branch_id, table_name, seats) VALUES (?, ?, ?, ?, ?)", id.toString(), businessId.toString(), branchId.toString(), name.trim(), seats); }
        catch (org.springframework.dao.DuplicateKeyException ex) { throw new ResponseStatusException(HttpStatus.CONFLICT, "That table name already exists at this branch"); }
        return new RestaurantTable(id, name.trim(), seats, true);
    }

    public List<KitchenTicket> kitchen(UUID userId, UUID businessId, UUID branchId) {
        requireBranch(userId, businessId, branchId);
        return jdbc.query("""
                SELECT kt.id, kt.sale_id, s.receipt_number, rt.table_name, kt.status, kt.created_at,
                       GROUP_CONCAT(CONCAT(si.quantity, ' × ', si.product_name) ORDER BY si.product_name SEPARATOR ', ') items
                FROM kitchen_tickets kt JOIN sales s ON s.id = kt.sale_id
                LEFT JOIN restaurant_tables rt ON rt.id = kt.table_id
                JOIN sale_items si ON si.sale_id = kt.sale_id
                WHERE kt.business_id = ? AND kt.branch_id = ? AND kt.status <> 'SERVED'
                GROUP BY kt.id, kt.sale_id, s.receipt_number, rt.table_name, kt.status, kt.created_at
                ORDER BY FIELD(kt.status, 'PENDING', 'PREPARING', 'READY'), kt.created_at
                """, (rs, n) -> new KitchenTicket(UUID.fromString(rs.getString("id")), UUID.fromString(rs.getString("sale_id")), rs.getString("receipt_number"), rs.getString("table_name"), rs.getString("status"), rs.getString("items"), rs.getTimestamp("created_at").toInstant()),
                businessId.toString(), branchId.toString());
    }

    @Transactional
    public KitchenTicket updateKitchen(UUID userId, UUID businessId, UUID branchId, UUID ticketId, String nextStatus) {
        requireBranch(userId, businessId, branchId);
        permissions.require(userId,businessId,"CREATE_SALES");
        String status = nextStatus.toUpperCase(java.util.Locale.ROOT);
        List<String> currentRows = jdbc.query("SELECT status FROM kitchen_tickets WHERE id = ? AND business_id = ? AND branch_id = ? FOR UPDATE", (rs, n) -> rs.getString(1), ticketId.toString(), businessId.toString(), branchId.toString());
        if (currentRows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Kitchen ticket not found");
        String current = currentRows.get(0);
        boolean valid = ("PENDING".equals(current) && List.of("PREPARING", "CANCELLED").contains(status)) ||
                ("PREPARING".equals(current) && "READY".equals(status)) || ("READY".equals(current) && "SERVED".equals(status));
        if (!valid) throw new ResponseStatusException(HttpStatus.CONFLICT, "That kitchen ticket status change is not allowed");
        jdbc.update("UPDATE kitchen_tickets SET status = ?, updated_at = ? WHERE id = ?", status, Timestamp.from(Instant.now()), ticketId.toString());
        return jdbc.query("""
                SELECT kt.id, kt.sale_id, s.receipt_number, rt.table_name, kt.status, kt.created_at,
                       GROUP_CONCAT(CONCAT(si.quantity, ' × ', si.product_name) ORDER BY si.product_name SEPARATOR ', ') items
                FROM kitchen_tickets kt JOIN sales s ON s.id = kt.sale_id LEFT JOIN restaurant_tables rt ON rt.id = kt.table_id
                JOIN sale_items si ON si.sale_id = kt.sale_id WHERE kt.id = ?
                GROUP BY kt.id, kt.sale_id, s.receipt_number, rt.table_name, kt.status, kt.created_at
                """, (rs, n) -> new KitchenTicket(UUID.fromString(rs.getString("id")), UUID.fromString(rs.getString("sale_id")), rs.getString("receipt_number"), rs.getString("table_name"), rs.getString("status"), rs.getString("items"), rs.getTimestamp("created_at").toInstant()), ticketId.toString()).getFirst();
    }

    private String requireBranch(UUID userId, UUID businessId, UUID branchId) {
        List<String> roles = jdbc.query("SELECT role FROM business_memberships WHERE business_id = ? AND user_id = ?", (rs, n) -> rs.getString(1), businessId.toString(), userId.toString());
        if (roles.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Business not found");
        int count = "OWNER".equals(roles.get(0))
                ? jdbc.queryForObject("SELECT COUNT(*) FROM business_branches WHERE business_id = ? AND id = ?", Integer.class, businessId.toString(), branchId.toString())
                : jdbc.queryForObject("SELECT COUNT(*) FROM business_membership_branches WHERE business_id = ? AND branch_id = ? AND user_id = ?", Integer.class, businessId.toString(), branchId.toString(), userId.toString());
        if (count == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found");
        return roles.get(0);
    }

    public record RestaurantTable(UUID id, String name, int seats, boolean active) {}
    public record KitchenTicket(UUID id, UUID saleId, String receiptNumber, String tableName, String status, String items, Instant createdAt) {}
}
