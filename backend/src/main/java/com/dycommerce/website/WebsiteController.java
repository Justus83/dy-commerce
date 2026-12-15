package com.dycommerce.website;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class WebsiteController {
    private static final TypeReference<List<Section>> SECTIONS = new TypeReference<>() {};
    private static final TypeReference<List<NavLink>> LINKS = new TypeReference<>() {};
    private static final List<String> FONTS=List.of("system-ui","Arial","Georgia","Verdana","Tahoma","Trebuchet MS","Times New Roman","Courier New");
    private final JdbcTemplate jdbc; private final ObjectMapper mapper;
    public WebsiteController(JdbcTemplate jdbc,ObjectMapper mapper){this.jdbc=jdbc;this.mapper=mapper;}

    @GetMapping("/api/businesses/{businessId}/website")
    public WebsiteDraft draft(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId){
        requireOwner(jwt,businessId);
        List<WebsiteRow> rows=jdbc.query("SELECT w.id,w.title,w.theme_color,w.enabled,w.font_family,w.navigation_json,w.custom_domain,w.domain_verification_token,w.custom_domain_verified,p.slug,p.title,p.content_json,p.published,p.updated_at FROM business_websites w LEFT JOIN business_web_pages p ON p.business_id=w.business_id WHERE w.business_id=? ORDER BY p.slug",(rs,n)->new WebsiteRow(UUID.fromString(rs.getString(1)),rs.getString(2),rs.getString(3),rs.getBoolean(4),rs.getString(5),links(rs.getString(6)),rs.getString(7),rs.getString(8),rs.getBoolean(9),rs.getString(10),rs.getString(11),rs.getString(12)==null?List.of():sections(rs.getString(12)),rs.getBoolean(13),rs.getTimestamp(14)==null?null:rs.getTimestamp(14).toInstant()),businessId.toString());
        if(rows.isEmpty())return new WebsiteDraft(null,"My business website","#176b4d",false,"system-ui",List.of(new NavLink("Home","home")),null,null,false,List.of(new PageEntry("home","Home",List.of(new Section("hero","Welcome","Discover our products and services.","","Shop now","/store/"+businessId)),false,null)));
        WebsiteRow first=rows.get(0);return new WebsiteDraft(first.id(),first.title(),first.themeColor(),first.enabled(),first.fontFamily(),first.navigation(),first.customDomain(),first.domainVerificationToken(),first.domainVerified(),rows.stream().filter(x->x.slug()!=null).map(x->new PageEntry(x.slug(),x.pageTitle(),x.sections(),x.published(),x.updatedAt())).toList());
    }

    @PutMapping("/api/businesses/{businessId}/website") @Transactional
    public WebsiteDraft save(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId,@Valid @RequestBody WebsiteUpdate input){
        requireOwner(jwt,businessId);if(!FONTS.contains(input.fontFamily()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a supported font");
        String domain=input.customDomain()==null||input.customDomain().isBlank()?null:normalizeDomain(input.customDomain());
        String token=jdbc.query("SELECT domain_verification_token FROM business_websites WHERE business_id=? AND custom_domain <=> ?",(rs,n)->rs.getString(1),businessId.toString(),domain).stream().findFirst().orElseGet(()->domain==null?null:UUID.randomUUID().toString().replace("-","")+UUID.randomUUID().toString().replace("-",""));
        UUID id=jdbc.query("SELECT id FROM business_websites WHERE business_id=?",(rs,n)->UUID.fromString(rs.getString(1)),businessId.toString()).stream().findFirst().orElseGet(UUID::randomUUID);
        try { jdbc.update("INSERT INTO business_websites(id,business_id,title,theme_color,enabled,font_family,navigation_json,custom_domain,domain_verification_token,custom_domain_verified) VALUES(?,?,?,?,?,?,CAST(? AS JSON),?,?,FALSE) ON DUPLICATE KEY UPDATE title=VALUES(title),theme_color=VALUES(theme_color),enabled=VALUES(enabled),font_family=VALUES(font_family),navigation_json=VALUES(navigation_json),domain_verification_token=IF(custom_domain <=> VALUES(custom_domain),domain_verification_token,VALUES(domain_verification_token)),custom_domain_verified=IF(custom_domain <=> VALUES(custom_domain),custom_domain_verified,FALSE),custom_domain=VALUES(custom_domain)",id.toString(),businessId.toString(),input.title().trim(),input.themeColor(),input.enabled(),input.fontFamily(),mapper.writeValueAsString(input.navigation()),domain,token); }
        catch(Exception ex){if(ex instanceof ResponseStatusException r)throw r;throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Website settings could not be saved");}
        for(PageInput page:input.pages())try{jdbc.update("INSERT INTO business_web_pages(id,business_id,slug,title,content_json,published) VALUES(?,?,?,?,CAST(? AS JSON),?) ON DUPLICATE KEY UPDATE title=VALUES(title),content_json=VALUES(content_json),published=VALUES(published)",UUID.randomUUID().toString(),businessId.toString(),page.slug().trim().toLowerCase(),page.title().trim(),mapper.writeValueAsString(page.sections()),page.published());}catch(Exception ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Website page content could not be saved");}
        return draft(jwt,businessId);
    }

    @PostMapping("/api/businesses/{businessId}/website/verify-domain")
    public WebsiteDraft verifyDomain(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId){
        requireOwner(jwt,businessId);Domain d=jdbc.query("SELECT custom_domain,domain_verification_token FROM business_websites WHERE business_id=? AND custom_domain IS NOT NULL",(rs,n)->new Domain(rs.getString(1),rs.getString(2)),businessId.toString()).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Add a custom domain first"));
        try{java.util.Hashtable<String,String> env=new java.util.Hashtable<>();env.put("java.naming.factory.initial","com.sun.jndi.dns.DnsContextFactory");javax.naming.directory.InitialDirContext context=new javax.naming.directory.InitialDirContext(env);javax.naming.directory.Attributes attrs=context.getAttributes("dns:/_dycommerce."+d.name(),new String[]{"TXT"});javax.naming.directory.Attribute txt=attrs.get("TXT");boolean found=false;if(txt!=null)for(int i=0;i<txt.size();i++)if(String.valueOf(txt.get(i)).replace("\"","").replace(" ","").equals("dycommerce-verification="+d.token()))found=true;jdbc.update("UPDATE business_websites SET custom_domain_verified=? WHERE business_id=?",found,businessId.toString());if(!found)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"DNS verification record was not found yet");return draft(jwt,businessId);}catch(ResponseStatusException ex){throw ex;}catch(Exception ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Could not check the domain DNS record yet");}
    }

    @GetMapping("/api/businesses/{businessId}/website/inquiries")
    public List<ContactSubmission> inquiries(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID businessId){requireOwner(jwt,businessId);return jdbc.query("SELECT id,page_slug,customer_name,customer_email,message,status,created_at FROM website_contact_submissions WHERE business_id=? ORDER BY created_at DESC LIMIT 200",(rs,n)->new ContactSubmission(UUID.fromString(rs.getString(1)),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6),rs.getTimestamp(7).toInstant()),businessId.toString());}

    @PostMapping("/api/sites/{businessId}/{slug}/contact") @ResponseStatus(HttpStatus.CREATED)
    public ContactReceipt contact(@PathVariable UUID businessId,@PathVariable String slug,@Valid @RequestBody ContactInput input){Integer published=jdbc.queryForObject("SELECT COUNT(*) FROM business_websites w JOIN business_web_pages p ON p.business_id=w.business_id WHERE w.business_id=? AND w.enabled=TRUE AND p.slug=? AND p.published=TRUE",Integer.class,businessId.toString(),slug.toLowerCase());if(published==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Published page not found");jdbc.update("INSERT INTO website_contact_submissions(id,business_id,page_slug,customer_name,customer_email,message) VALUES(?,?,?,?,?,?)",UUID.randomUUID().toString(),businessId.toString(),slug.toLowerCase(),input.name().trim(),input.email().trim().toLowerCase(),input.message().trim());return new ContactReceipt("Thanks. Your message was sent to the business.");}

    @GetMapping("/api/sites/{businessId}/{slug}")
    public PublicSite published(@PathVariable UUID businessId,@PathVariable String slug){PublicPage page=jdbc.query("SELECT w.title,w.theme_color,w.font_family,w.navigation_json,p.title,p.content_json FROM business_websites w JOIN business_web_pages p ON p.business_id=w.business_id WHERE w.business_id=? AND w.enabled=TRUE AND p.slug=? AND p.published=TRUE",(rs,n)->new PublicPage(rs.getString(1),rs.getString(2),rs.getString(3),links(rs.getString(4)),rs.getString(5),sections(rs.getString(6))),businessId.toString(),slug.toLowerCase()).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Published website page not found"));return site(businessId,page);}

    @GetMapping("/api/sites/current/{slug}")
    public PublicSite publishedOnDomain(@PathVariable String slug,@RequestHeader(value="Host",required=false) String host){if(host==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND);String domain=host.split(":")[0].toLowerCase(Locale.ROOT);UUID id=jdbc.query("SELECT business_id FROM business_websites WHERE custom_domain=? AND custom_domain_verified=TRUE AND enabled=TRUE",(rs,n)->UUID.fromString(rs.getString(1)),domain).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));return published(id,slug);}

    private PublicSite site(UUID businessId,PublicPage page){List<SiteProduct> products=jdbc.query("SELECT p.id,v.id,p.name,v.name,v.selling_price,v.sku,COALESCE(SUM(bs.quantity),0) FROM inventory_products p JOIN inventory_variants v ON v.product_id=p.id AND v.business_id=p.business_id LEFT JOIN branch_stock bs ON bs.business_id=v.business_id AND bs.variant_id=v.id WHERE p.business_id=? AND p.active=TRUE AND v.batch_tracked=FALSE AND v.serial_tracked=FALSE GROUP BY p.id,v.id,p.name,v.name,v.selling_price,v.sku ORDER BY p.name LIMIT 60",(rs,n)->new SiteProduct(UUID.fromString(rs.getString(1)),UUID.fromString(rs.getString(2)),rs.getString(3),rs.getString(4),rs.getBigDecimal(5),rs.getString(6),rs.getBigDecimal(7)),businessId.toString());return new PublicSite(businessId,page.title(),page.themeColor(),page.fontFamily(),page.navigation(),page.pageTitle(),page.sections(),products);}
    private List<Section> sections(String json){try{return mapper.readValue(json,SECTIONS);}catch(Exception e){return List.of();}}
    private List<NavLink> links(String json){try{return mapper.readValue(json,LINKS);}catch(Exception e){return List.of();}}
    private String normalizeDomain(String raw){String domain=raw.trim().toLowerCase(Locale.ROOT).replaceFirst("^https?://","").replaceAll("/.*$","");if(!domain.matches("(?=.{1,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}"))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter a valid domain without a path");return domain;}
    private void requireOwner(Jwt jwt,UUID id){Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM business_memberships WHERE business_id=? AND user_id=? AND role='OWNER'",Integer.class,id.toString(),jwt.getSubject());if(count==0)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only the business owner can manage its website");}

    public record WebsiteUpdate(@NotBlank @Size(max=180) String title,@NotBlank @Pattern(regexp="^#[0-9a-fA-F]{6}$") String themeColor,boolean enabled,@NotEmpty @Size(max=20) List<@Valid PageInput> pages,@NotBlank String fontFamily,List<@Valid NavLink> navigation,@Size(max=253) String customDomain){public WebsiteUpdate{if(navigation==null)navigation=List.of();}}
    public record PageInput(@NotBlank @Pattern(regexp="^[a-zA-Z0-9-]{1,100}$") String slug,@NotBlank @Size(max=180) String title,@NotNull @Size(max=40) List<@Valid Section> sections,boolean published){}
    public record Section(@NotBlank @Pattern(regexp="^(hero|text|image|products|contact|form|chat)$") String type,@Size(max=180) String heading,@Size(max=4000) String body,@Size(max=1000) @Pattern(regexp="^(|https?://[^\\s]+|/api/public-media/[0-9a-fA-F-]{36}/[0-9a-fA-F-]{36})$") String imageUrl,@Size(max=80) String buttonLabel,@Size(max=500) @Pattern(regexp="^(|/(?!/)[^\\s]*|https?://[^\\s]+)$") String buttonUrl){}
    public record NavLink(@NotBlank @Size(max=80) String label,@NotBlank @Pattern(regexp="^[a-zA-Z0-9-]{1,100}$") String slug){}
    public record WebsiteDraft(UUID id,String title,String themeColor,boolean enabled,String fontFamily,List<NavLink> navigation,String customDomain,String domainVerificationToken,boolean domainVerified,List<PageEntry> pages){}
    private record WebsiteRow(UUID id,String title,String themeColor,boolean enabled,String fontFamily,List<NavLink> navigation,String customDomain,String domainVerificationToken,boolean domainVerified,String slug,String pageTitle,List<Section> sections,boolean published,Instant updatedAt){}
    public record PageEntry(String slug,String title,List<Section> sections,boolean published,Instant updatedAt){}
    public record PublicSite(UUID businessId,String websiteTitle,String themeColor,String fontFamily,List<NavLink> navigation,String pageTitle,List<Section> sections,List<SiteProduct> products){}
    public record SiteProduct(UUID productId,UUID variantId,String productName,String variantName,java.math.BigDecimal price,String sku,java.math.BigDecimal available){}
    public record ContactInput(@NotBlank @Size(max=120) String name,@NotBlank @Email @Size(max=254) String email,@NotBlank @Size(max=4000) String message){}
    public record ContactReceipt(String message){}
    public record ContactSubmission(UUID id,String pageSlug,String name,String email,String message,String status,Instant createdAt){}
    private record PublicPage(String title,String themeColor,String fontFamily,List<NavLink> navigation,String pageTitle,List<Section> sections){}
    private record Domain(String name,String token){}
}
