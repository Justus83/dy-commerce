package com.dycommerce.platform;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/templates")
public class TemplateCatalogController {
    private final JdbcTemplate jdbc;
    public TemplateCatalogController(JdbcTemplate jdbc){this.jdbc=jdbc;}
    @GetMapping("/{type}") public List<Template> templates(@PathVariable String type){String t=type.toUpperCase();if(!List.of("WEBSITE","POS").contains(t))throw new ResponseStatusException(HttpStatus.NOT_FOUND);return jdbc.query("SELECT id,template_type,code,name,business_type,configuration_json FROM platform_templates WHERE template_type=? AND active=TRUE ORDER BY business_type,name",(rs,n)->new Template(UUID.fromString(rs.getString(1)),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6)),t);}
    public record Template(UUID id,String type,String code,String name,String businessType,String configurationJson){}
}
