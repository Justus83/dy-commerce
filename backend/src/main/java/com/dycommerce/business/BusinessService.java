package com.dycommerce.business;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Base64;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.math.BigDecimal;
import tools.jackson.databind.ObjectMapper;
import com.dycommerce.audit.BusinessActivityService;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BusinessService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final BusinessActivityService activity;

    public BusinessService(JdbcTemplate jdbc,ObjectMapper mapper,BusinessActivityService activity) { this.jdbc = jdbc; this.mapper=mapper; this.activity=activity; }

    @Transactional
    public BusinessSummary create(UUID userId, String rawName, String requestedType) {
        UUID businessId = UUID.randomUUID();
        Instant createdAt = Instant.now();
        String name = rawName.trim();
        String type=requestedType==null?"GENERAL_RETAIL":requestedType.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("GENERAL_RETAIL", "RESTAURANT", "PHARMACY", "FASHION", "SUPERMARKET", "ELECTRONICS", "HARDWARE", "BEAUTY_COSMETICS", "OTHER").contains(type))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a supported business type");
        jdbc.update("INSERT INTO businesses (id, name, business_type, created_at) VALUES (?, ?, ?, ?)", businessId.toString(), name, type, Timestamp.from(createdAt));
        jdbc.update("INSERT INTO business_memberships (business_id, user_id, role, joined_at) VALUES (?, ?, 'OWNER', ?)", businessId.toString(), userId.toString(), Timestamp.from(createdAt));
        UUID branchId=UUID.randomUUID();
        jdbc.update("INSERT INTO business_branches(id,business_id,name,created_at) VALUES(?,?,?,?)",branchId.toString(),businessId.toString(),"Main Branch",Timestamp.from(createdAt));
        jdbc.update("INSERT INTO business_pos_configs(business_id,config_json,updated_by) VALUES(?,CAST(? AS JSON),?)",businessId.toString(),starterPos(type),userId.toString());
        UUID websiteId=UUID.randomUUID();
        try {
            jdbc.update("INSERT INTO business_websites(id,business_id,title,theme_color,enabled,font_family,navigation_json) VALUES(?,?,?, ?,FALSE,'system-ui',CAST(? AS JSON))",websiteId.toString(),businessId.toString(),name+" Website",theme(type),"[{\"label\":\"Home\",\"slug\":\"home\"}]");
            jdbc.update("INSERT INTO business_web_pages(id,business_id,slug,title,content_json,published) VALUES(?,?, 'home', ?,CAST(? AS JSON),FALSE)",UUID.randomUUID().toString(),businessId.toString(),"Home",starterWebsite(name,type));
        } catch(Exception ex) { throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,"Could not prepare the business website starter"); }
        if("RESTAURANT".equals(type))for(int i=1;i<=10;i++)jdbc.update("INSERT INTO restaurant_tables(id,business_id,branch_id,table_name,seats) VALUES(?,?,?,?,?)",UUID.randomUUID().toString(),businessId.toString(),branchId.toString(),"Table "+i,2);
        activity.record(businessId,userId,"BUSINESS_CREATED","BUSINESS",businessId,"Created "+type+" business "+name);
        return new BusinessSummary(businessId, name, "OWNER", createdAt);
    }

    private String starterPos(String type){
        String layout="RESTAURANT".equals(type)?"CART_FIRST":"PRODUCTS_FIRST";
        boolean scale="SUPERMARKET".equals(type);
        String hint=switch(type){case "RESTAURANT"->"Search menu items or scan a barcode";case "PHARMACY"->"Find medicine by name, SKU, or barcode";case "SUPERMARKET"->"Scan product or enter weighted item";case "ELECTRONICS"->"Find item by name, SKU, barcode, or IMEI";case "FASHION"->"Find item by name, SKU, barcode, color, or size";case "HARDWARE"->"Find tools, materials, or parts by SKU/barcode";case "BEAUTY_COSMETICS"->"Find beauty and personal care products";default->"Search or scan products";};
        try{return mapper.writeValueAsString(Map.of("layout",layout,"denseTiles","SUPERMARKET".equals(type),"showScaleTools",scale,"showStockCounts",true,"searchHint",hint));}catch(Exception e){throw new IllegalStateException(e);}
    }
    private String theme(String type){return switch(type){case "RESTAURANT"->"#9a4f24";case "PHARMACY"->"#147d75";case "FASHION"->"#6d3b72";case "SUPERMARKET"->"#377a3c";case "ELECTRONICS"->"#2458a6";case "HARDWARE"->"#72543b";case "BEAUTY_COSMETICS"->"#a04478";default->"#176b4d";};}
    private String starterWebsite(String name,String type){
        String intro=switch(type){case "RESTAURANT"->"Explore our menu and get in touch to plan your visit.";case "PHARMACY"->"Browse our product catalog and contact our team for assistance.";case "FASHION"->"Discover our latest collection and find your next favorite style.";case "SUPERMARKET"->"Shop everyday essentials from our current selection.";case "ELECTRONICS"->"Explore our electronics catalog and speak with our team.";case "HARDWARE"->"Find tools, building materials, and supplies for your next project.";case "BEAUTY_COSMETICS"->"Explore beauty, cosmetics, and personal care from our current selection.";default->"Explore our products and services or contact our team.";};
        try{return mapper.writeValueAsString(List.of(Map.of("type","hero","heading","Welcome to "+name,"body",intro,"imageUrl","","buttonLabel","Browse our store","buttonUrl","/store"),Map.of("type","products","heading",switch(type){case "RESTAURANT"->"Popular menu items";case "FASHION"->"Featured collection";case "PHARMACY"->"Browse products";default->"Our products";},"body","Our current catalog and availability.","imageUrl","","buttonLabel","View store","buttonUrl","/store"),Map.of("type","contact","heading","Contact us","body","Questions? Send our team a message.","imageUrl","","buttonLabel","Send a message","buttonUrl","")));}catch(Exception e){throw new IllegalStateException(e);}
    }

    public List<BusinessSummary> listForUser(UUID userId) {
        return jdbc.query("""
                SELECT b.id, b.name, m.role, b.created_at FROM businesses b
                JOIN business_memberships m ON m.business_id = b.id WHERE m.user_id = ? AND b.platform_status='ACTIVE'
                ORDER BY m.joined_at, b.name
                """, (rs, n) -> new BusinessSummary(UUID.fromString(rs.getString("id")), rs.getString("name"), rs.getString("role"), rs.getTimestamp("created_at").toInstant()), userId.toString());
    }

    public BusinessSummary getForUser(UUID userId, UUID businessId) {
        return jdbc.query("""
                SELECT b.id, b.name, m.role, b.created_at FROM businesses b
                JOIN business_memberships m ON m.business_id = b.id WHERE m.user_id = ? AND b.id = ?
                """, (rs, n) -> new BusinessSummary(UUID.fromString(rs.getString("id")), rs.getString("name"), rs.getString("role"), rs.getTimestamp("created_at").toInstant()), userId.toString(), businessId.toString())
                .stream().findFirst().orElseThrow(() -> notFound("Business not found"));
    }

    public List<BranchSummary> listBranches(UUID userId, UUID businessId) {
        String role = roleFor(userId, businessId);
        if ("OWNER".equals(role)) {
            return jdbc.query("SELECT id, name, created_at FROM business_branches WHERE business_id = ? ORDER BY name",
                    (rs, n) -> new BranchSummary(UUID.fromString(rs.getString("id")), rs.getString("name"), rs.getTimestamp("created_at").toInstant()), businessId.toString());
        }
        return jdbc.query("""
                SELECT b.id, b.name, b.created_at FROM business_branches b
                JOIN business_membership_branches mb ON mb.branch_id = b.id AND mb.business_id = b.business_id
                WHERE b.business_id = ? AND mb.user_id = ? ORDER BY b.name
                """, (rs, n) -> new BranchSummary(UUID.fromString(rs.getString("id")), rs.getString("name"), rs.getTimestamp("created_at").toInstant()), businessId.toString(), userId.toString());
    }

    @Transactional
    public BranchSummary createBranch(UUID userId, UUID businessId, String rawName) {
        String role = roleFor(userId, businessId);
        if (!List.of("OWNER","ADMINISTRATOR","MANAGER").contains(role)) throw forbidden("Only an owner, administrator or manager can create branches");
        assertSubscriptionCapacity(businessId, true);
        String name = rawName.trim();
        UUID branchId = UUID.randomUUID();
        Instant now = Instant.now();
        try {
            jdbc.update("INSERT INTO business_branches (id, business_id, name, created_at) VALUES (?, ?, ?, ?)", branchId.toString(), businessId.toString(), name, Timestamp.from(now));
        } catch (org.springframework.dao.DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A branch with this name already exists");
        }
        if (!"OWNER".equals(role)) assignBranches(businessId, userId, List.of(branchId));
        activity.record(businessId,userId,"BRANCH_CREATED","BRANCH",branchId,"Created branch "+name);
        return new BranchSummary(branchId, name, now);
    }

    public List<MemberSummary> listMembers(UUID userId, UUID businessId) {
        String role = roleFor(userId, businessId);
        if (!List.of("OWNER","ADMINISTRATOR","MANAGER").contains(role)) throw forbidden("Only an owner, administrator or manager can view the team");
        return jdbc.query("""
                SELECT u.id, u.full_name, u.email, m.role, m.joined_at
                FROM business_memberships m JOIN app_users u ON u.id = m.user_id
                WHERE m.business_id = ? ORDER BY FIELD(m.role, 'OWNER', 'ADMINISTRATOR', 'MANAGER', 'SALESPERSON', 'CASHIER'), u.full_name
                """, (rs, n) -> new MemberSummary(UUID.fromString(rs.getString("id")), rs.getString("full_name"), rs.getString("email"), rs.getString("role"), branchIds(businessId, UUID.fromString(rs.getString("id"))), rs.getTimestamp("joined_at").toInstant()), businessId.toString());
    }

    public BusinessSettings getSettings(UUID userId, UUID businessId) {
        roleFor(userId, businessId);
        return jdbc.query("""
                SELECT id, name, business_type, logo_url, address, contact_phone, contact_email, website,
                       currency, time_zone, tax_name, tax_rate, receipt_footer, receipt_show_logo,
                       accept_cash, accept_card, accept_digital
                FROM businesses WHERE id = ?
                """, (rs, n) -> new BusinessSettings(
                UUID.fromString(rs.getString("id")), rs.getString("name"), rs.getString("business_type"),
                rs.getString("logo_url"), rs.getString("address"), rs.getString("contact_phone"),
                rs.getString("contact_email"), rs.getString("website"), rs.getString("currency").trim(),
                rs.getString("time_zone"), rs.getString("tax_name"), rs.getBigDecimal("tax_rate"),
                rs.getString("receipt_footer"), rs.getBoolean("receipt_show_logo"),
                rs.getBoolean("accept_cash"), rs.getBoolean("accept_card"), rs.getBoolean("accept_digital")), businessId.toString())
                .stream().findFirst().orElseThrow(() -> notFound("Business not found"));
    }

    @Transactional
    public BusinessSettings saveSettings(UUID userId, UUID businessId, SettingsUpdate settings) {
        if (!"OWNER".equals(roleFor(userId, businessId))) throw forbidden("Only the business owner can change business settings");
        String type = settings.businessType().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("GENERAL_RETAIL", "RESTAURANT", "PHARMACY", "FASHION", "SUPERMARKET", "ELECTRONICS", "HARDWARE", "BEAUTY_COSMETICS", "OTHER").contains(type))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a supported business type");
        String currency = settings.currency().trim().toUpperCase(Locale.ROOT);
        if (!currency.matches("[A-Z]{3}")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Currency must be a three-letter code, such as KES");
        try { ZoneId.of(settings.timeZone().trim()); }
        catch (Exception ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid time zone, such as Africa/Nairobi"); }

        jdbc.update("""
                UPDATE businesses SET name = ?, business_type = ?, logo_url = ?, address = ?, contact_phone = ?,
                    contact_email = ?, website = ?, currency = ?, time_zone = ?, tax_name = ?, tax_rate = ?,
                    receipt_footer = ?, receipt_show_logo = ?, accept_cash = ?, accept_card = ?, accept_digital = ?
                WHERE id = ?
                """, settings.name().trim(), type, nullable(settings.logoUrl()), clean(settings.address()),
                clean(settings.contactPhone()), clean(settings.contactEmail()), clean(settings.website()), currency,
                settings.timeZone().trim(), settings.taxName().trim(), settings.taxRate(), clean(settings.receiptFooter()),
                settings.receiptShowLogo(), settings.acceptCash(), settings.acceptCard(), settings.acceptDigital(), businessId.toString());
        activity.record(businessId,userId,"BUSINESS_SETTINGS_UPDATED","BUSINESS",businessId,"Updated business profile, locale, tax, receipt and payment settings");
        return getSettings(userId, businessId);
    }

    private String nullable(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private String clean(String value) { return value == null ? "" : value.trim(); }

    @Transactional
    public MemberSummary addMember(UUID actorId, UUID businessId, String rawEmail, String rawRole, List<UUID> branchIds) {
        String actorRole = roleFor(actorId, businessId);
        String role = rawRole == null ? "" : rawRole.trim().toUpperCase(Locale.ROOT);
        if (!List.of("OWNER","ADMINISTRATOR","MANAGER").contains(actorRole)) throw forbidden("Only an owner, administrator or manager can add staff");
        if (!"OWNER".equals(actorRole) && !List.of("SALESPERSON","CASHIER").contains(role)) throw forbidden("Managers and administrators can add cashiers or salespeople only");
        if (!List.of("ADMINISTRATOR","MANAGER","CASHIER","SALESPERSON").contains(role)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose administrator, manager, cashier, or salesperson");
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        List<String> ids = jdbc.query("SELECT id FROM app_users WHERE email = ?", (rs, n) -> rs.getString("id"), email);
        if (ids.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No account exists for that email. Ask the person to create an account first.");
        UUID memberId = UUID.fromString(ids.get(0));
        if (jdbc.queryForObject("SELECT COUNT(*) FROM business_memberships WHERE business_id = ? AND user_id = ?", Integer.class, businessId.toString(), memberId.toString()) > 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This person is already a member of the business");
        assertSubscriptionCapacity(businessId, false);
        validateBranches(businessId, branchIds);
        jdbc.update("INSERT INTO business_memberships (business_id, user_id, role) VALUES (?, ?, ?)", businessId.toString(), memberId.toString(), role);
        assignBranches(businessId, memberId, branchIds);
        activity.record(businessId,actorId,"MEMBER_ADDED","BUSINESS_MEMBER",memberId,"Added staff member with role "+role);
        return listMembers(actorId, businessId).stream().filter(m -> m.id().equals(memberId)).findFirst().orElseThrow();
    }

    @Transactional
    public InvitationCreated inviteMember(UUID actorId,UUID businessId,String rawEmail,String rawRole,List<UUID> branchIds){String actorRole=roleFor(actorId,businessId);String role=rawRole==null?"":rawRole.trim().toUpperCase(Locale.ROOT);if(!List.of("OWNER","ADMINISTRATOR","MANAGER").contains(actorRole))throw forbidden("Only an owner, administrator or manager can invite staff");if(!"OWNER".equals(actorRole)&&!List.of("SALESPERSON","CASHIER").contains(role))throw forbidden("Managers and administrators can invite cashiers or salespeople only");if(!List.of("ADMINISTRATOR","MANAGER","CASHIER","SALESPERSON").contains(role))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose administrator, manager, cashier, or salesperson");String email=rawEmail.trim().toLowerCase(Locale.ROOT);validateBranches(businessId,branchIds);String token=randomToken();UUID id=UUID.randomUUID();jdbc.update("UPDATE business_staff_invitations SET revoked_at=CURRENT_TIMESTAMP(6) WHERE business_id=? AND invite_email=? AND accepted_at IS NULL AND revoked_at IS NULL",businessId.toString(),email);jdbc.update("INSERT INTO business_staff_invitations(id,business_id,invite_email,role,branch_ids_text,token_hash,invited_by,expires_at) VALUES(?,?,?,?,?,?,?,?)",id.toString(),businessId.toString(),email,role,branchIds.stream().map(UUID::toString).collect(java.util.stream.Collectors.joining(",")),sha256(token),actorId.toString(),Timestamp.from(Instant.now().plusSeconds(7*24*60*60)));return new InvitationCreated(id,email,role,token,Instant.now().plusSeconds(7*24*60*60));}

    @Transactional
    public void archive(UUID actorId,UUID businessId){if(!"OWNER".equals(roleFor(actorId,businessId)))throw forbidden("Only the owner can archive this business");jdbc.update("UPDATE businesses SET platform_status='ARCHIVED',platform_status_reason='Archived by business owner',archived_at=CURRENT_TIMESTAMP(6) WHERE id=?",businessId.toString());activity.record(businessId,actorId,"BUSINESS_ARCHIVED","BUSINESS",businessId,"Archived the business");}

    @Transactional
    public BusinessSummary acceptInvitation(UUID userId,String rawToken){String hash=sha256(rawToken);Invitation row=jdbc.query("SELECT i.id,i.business_id,i.invite_email,i.role,i.branch_ids_text,i.expires_at,u.email FROM business_staff_invitations i JOIN app_users u ON u.id=? WHERE i.token_hash=? AND i.accepted_at IS NULL AND i.revoked_at IS NULL FOR UPDATE",(rs,n)->new Invitation(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getString(5),rs.getTimestamp(6).toInstant(),rs.getString(7)),userId.toString(),hash).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Invitation is invalid or already used"));if(row.expiresAt().isBefore(Instant.now()))throw new ResponseStatusException(HttpStatus.GONE,"Invitation has expired");if(!row.email().equalsIgnoreCase(row.inviteEmail()))throw forbidden("Sign in with the email address this invitation was sent to");if(jdbc.queryForObject("SELECT COUNT(*) FROM business_memberships WHERE business_id=? AND user_id=?",Integer.class,row.businessId().toString(),userId.toString())>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"You are already a member of this business");assertSubscriptionCapacity(row.businessId(),false);List<UUID> branches=row.branchIds().isBlank()?List.of():java.util.Arrays.stream(row.branchIds().split(",")).map(UUID::fromString).toList();validateBranches(row.businessId(),branches);jdbc.update("INSERT INTO business_memberships(business_id,user_id,role) VALUES(?,?,?)",row.businessId().toString(),userId.toString(),row.role());assignBranches(row.businessId(),userId,branches);jdbc.update("UPDATE business_staff_invitations SET accepted_at=CURRENT_TIMESTAMP(6) WHERE id=?",row.id().toString());return getForUser(userId,row.businessId());}

    @Transactional
    public void removeMember(UUID actorId,UUID businessId,UUID memberId){if(!"OWNER".equals(roleFor(actorId,businessId)))throw forbidden("Only the business owner can remove staff");if(actorId.equals(memberId)||"OWNER".equals(roleFor(memberId,businessId)))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"The owner cannot be removed");jdbc.update("DELETE FROM business_memberships WHERE business_id=? AND user_id=?",businessId.toString(),memberId.toString());activity.record(businessId,actorId,"MEMBER_REMOVED","BUSINESS_MEMBER",memberId,"Removed a staff member");}

    private String randomToken(){byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);}
    private String sha256(String value){try{return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception ex){throw new IllegalStateException(ex);}}

    private String roleFor(UUID userId, UUID businessId) {
        return jdbc.query("SELECT role FROM business_memberships WHERE business_id = ? AND user_id = ?", (rs, n) -> rs.getString("role"), businessId.toString(), userId.toString())
                .stream().findFirst().orElseThrow(() -> notFound("Business not found"));
    }

    private void assertSubscriptionCapacity(UUID businessId,boolean branches) {
        List<Integer> limits=jdbc.query("SELECT "+(branches?"p.max_branches":"p.max_users")+" FROM business_subscriptions s JOIN subscription_plans p ON p.id=s.plan_id WHERE s.business_id=? FOR UPDATE",(rs,n)->(Integer)rs.getObject(1),businessId.toString());
        if(limits.isEmpty()||limits.get(0)==null)return;
        int current=jdbc.queryForObject(branches?"SELECT COUNT(*) FROM business_branches WHERE business_id=?":"SELECT COUNT(*) FROM business_memberships WHERE business_id=?",Integer.class,businessId.toString());
        if(current>=limits.get(0))throw new ResponseStatusException(HttpStatus.CONFLICT,branches?"Your subscription branch limit has been reached":"Your subscription user limit has been reached");
    }

    private List<UUID> branchIds(UUID businessId, UUID userId) {
        return jdbc.query("SELECT branch_id FROM business_membership_branches WHERE business_id = ? AND user_id = ? ORDER BY branch_id",
                (rs, n) -> UUID.fromString(rs.getString("branch_id")), businessId.toString(), userId.toString());
    }

    private void validateBranches(UUID businessId, List<UUID> branchIds) {
        if (branchIds == null || branchIds.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one branch for this staff member");
        for (UUID id : branchIds) {
            if (jdbc.queryForObject("SELECT COUNT(*) FROM business_branches WHERE business_id = ? AND id = ?", Integer.class, businessId.toString(), id.toString()) == 0)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A selected branch does not belong to this business");
        }
    }

    private void assignBranches(UUID businessId, UUID userId, List<UUID> branchIds) {
        if (branchIds == null) return;
        for (UUID branchId : branchIds) jdbc.update("INSERT INTO business_membership_branches (business_id, user_id, branch_id) VALUES (?, ?, ?)", businessId.toString(), userId.toString(), branchId.toString());
    }

    private ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
    private ResponseStatusException forbidden(String message) { return new ResponseStatusException(HttpStatus.FORBIDDEN, message); }

    public record BusinessSummary(UUID id, String name, String role, Instant createdAt) {}
    public record BranchSummary(UUID id, String name, Instant createdAt) {}
    public record MemberSummary(UUID id, String fullName, String email, String role, List<UUID> branchIds, Instant joinedAt) {}
    public record InvitationCreated(UUID id,String email,String role,String token,Instant expiresAt){}
    private record Invitation(UUID id,UUID businessId,String inviteEmail,String role,String branchIds,Instant expiresAt,String email){}
    public record BusinessSettings(UUID businessId, String name, String businessType, String logoUrl,
                                   String address, String contactPhone, String contactEmail, String website,
                                   String currency, String timeZone, String taxName, BigDecimal taxRate,
                                   String receiptFooter, boolean receiptShowLogo, boolean acceptCash,
                                   boolean acceptCard, boolean acceptDigital) {}
    public record SettingsUpdate(String name, String businessType, String logoUrl, String address,
                                 String contactPhone, String contactEmail, String website, String currency,
                                 String timeZone, String taxName, BigDecimal taxRate, String receiptFooter,
                                 boolean receiptShowLogo, boolean acceptCash, boolean acceptCard,
                                 boolean acceptDigital) {}
}
