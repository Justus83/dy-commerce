package com.dycommerce.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import com.dycommerce.auth.AuthController.AuthResponse;
import com.dycommerce.auth.AuthController.LoginRequest;
import com.dycommerce.auth.AuthController.RegisterRequest;
import com.dycommerce.auth.AuthController.UserSummary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final String issuer;
    private final Duration tokenLifetime;

    public AuthService(JdbcTemplate jdbc,
                       PasswordEncoder passwordEncoder,
                       JwtEncoder jwtEncoder,
                       @Value("${app.security.jwt.issuer}") String issuer,
                       @Value("${app.security.jwt.lifetime}") Duration tokenLifetime) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.issuer = issuer;
        this.tokenLifetime = tokenLifetime;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();
        try {
            jdbc.update("INSERT INTO app_users (id, full_name, email, password_hash, created_at) VALUES (?, ?, ?, ?, ?)",
                    userId.toString(), request.fullName().trim(), email,
                    passwordEncoder.encode(request.password()), java.sql.Timestamp.from(now));
        } catch (DuplicateKeyException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        return issueToken(userId, request.fullName().trim(), email, now);
    }

    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        return jdbc.query("SELECT id, full_name, email, password_hash FROM app_users WHERE email = ?",
                        (rs, rowNum) -> new Account(
                                UUID.fromString(rs.getString("id")),
                                rs.getString("full_name"),
                                rs.getString("email"),
                                rs.getString("password_hash")), email)
                .stream()
                .filter(account -> passwordEncoder.matches(request.password(), account.passwordHash()))
                .findFirst()
                .map(account -> issueToken(account.id(), account.fullName(), account.email(), Instant.now()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect"));
    }

    public UserSummary currentUser(String userId) {
        return jdbc.query("SELECT id, full_name, email FROM app_users WHERE id = ?",
                        (rs, rowNum) -> new UserSummary(
                                rs.getString("id"), rs.getString("full_name"), rs.getString("email")), userId)
                .stream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account no longer exists"));
    }

    private AuthResponse issueToken(UUID userId, String fullName, String email, Instant now) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(now.plus(tokenLifetime))
                .claim("email", email)
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new AuthResponse(token, "Bearer", tokenLifetime.toSeconds(),
                new UserSummary(userId.toString(), fullName, email));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private record Account(UUID id, String fullName, String email, String passwordHash) {}
}
