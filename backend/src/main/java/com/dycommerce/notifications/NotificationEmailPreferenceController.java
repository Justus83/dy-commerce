package com.dycommerce.notifications;

import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications/email-preferences")
public class NotificationEmailPreferenceController {
    private final JdbcTemplate jdbc;
    public NotificationEmailPreferenceController(JdbcTemplate jdbc){this.jdbc=jdbc;}
    @GetMapping public Preferences get(@AuthenticationPrincipal Jwt jwt){return jdbc.query("SELECT email_enabled FROM user_notification_preferences WHERE user_id=?",(rs,n)->new Preferences(rs.getBoolean(1)),jwt.getSubject()).stream().findFirst().orElse(new Preferences(false));}
    @PutMapping public Preferences save(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Preferences input){jdbc.update("INSERT INTO user_notification_preferences(user_id,email_enabled) VALUES(?,?) ON DUPLICATE KEY UPDATE email_enabled=VALUES(email_enabled)",jwt.getSubject(),input.emailEnabled());return input;}
    public record Preferences(@NotNull Boolean emailEnabled){}
}
