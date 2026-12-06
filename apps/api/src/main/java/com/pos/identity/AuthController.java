package com.pos.identity;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/auth")
public class AuthController {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthController(JdbcTemplate jdbc, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public record BootstrapRequest(String email, String password) {}
    public record LoginRequest(String principal, String password) {}
    public record RefreshRequest(String refreshToken) {}

    @PostMapping("/bootstrap")
    public ResponseEntity<?> bootstrap(@RequestBody BootstrapRequest request) {
        Integer count = jdbc.queryForObject("select count(*) from users", Integer.class);
        if (count != null && count > 0) return ResponseEntity.status(409).body(Map.of("code", "REGISTRATION_CLOSED"));
        if (request.email() == null || !request.email().matches("^[^@]+@[^@]+\\.[^@]+$")) {
            return ResponseEntity.badRequest().body(Map.of("code", "INVALID_EMAIL"));
        }
        if (request.password() == null || request.password().length() < 8) {
            return ResponseEntity.badRequest().body(Map.of("code", "WEAK_PASSWORD"));
        }
        UUID id = UUID.randomUUID();
        jdbc.update("insert into users(id, tenant_id, role, email, credential_hash, must_change_password, status) values (?, null, 'SUPER_ADMIN', ?, ?, false, 'ACTIVE')",
                id, request.email().toLowerCase(), passwordEncoder.encode(request.password()));
        jdbc.update("insert into audit_log(actor, actor_role, action, entity, entity_id, after_data) values (?, 'SUPER_ADMIN', 'USER_CREATE', 'user', ?, to_jsonb(?::text))",
                id, id.toString(), "bootstrap super admin");
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id, "role", "SUPER_ADMIN"));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        if (request.principal() == null || request.password() == null) {
            return ResponseEntity.status(401).body(Map.of("code", "INVALID_CREDENTIALS"));
        }
        var rows = jdbc.query("select id, tenant_id, role, credential_hash, status, failed_logins, locked_until, must_change_password from users where lower(email)=lower(?) or username=? limit 1",
                rs -> rs.next() ? new Object[]{rs.getObject("id", UUID.class), rs.getObject("tenant_id", UUID.class), rs.getString("role"), rs.getString("credential_hash"), rs.getString("status"), rs.getInt("failed_logins"), rs.getTimestamp("locked_until") == null ? null : rs.getTimestamp("locked_until").toInstant(), rs.getBoolean("must_change_password")} : null,
                request.principal(), request.principal());
        if (rows == null) return invalidLogin(null);
        UUID id = (UUID) rows[0];
        UUID tenantId = (UUID) rows[1];
        String role = (String) rows[2];
        String hash = (String) rows[3];
        String status = (String) rows[4];
        int failed = (int) rows[5];
        Instant lockedUntil = (Instant) rows[6];
        boolean mustChange = (boolean) rows[7];
        if ("INACTIVE".equals(status) || lockedUntil != null && lockedUntil.isAfter(Instant.now())) {
            return ResponseEntity.status(403).body(Map.of("code", "ACCOUNT_LOCKED_OR_INACTIVE"));
        }
        if (!passwordEncoder.matches(request.password(), hash)) {
            int next = failed + 1;
            Instant lock = next >= 6 ? Instant.now().plus(15, ChronoUnit.MINUTES) : null;
            jdbc.update("update users set failed_logins=?, locked_until=? where id=?", next, lock == null ? null : java.sql.Timestamp.from(lock), id);
            jdbc.update("insert into audit_log(actor, actor_role, tenant_id, action, entity, entity_id) values (?, ?, ?, 'LOGIN_FAILED', 'user', ?)",
                    id, role, tenantId, id.toString());
            return invalidLogin(lock != null ? "ACCOUNT_LOCKED" : null);
        }
        if (tenantId != null) {
            Integer suspended = jdbc.queryForObject("select count(*) from tenants where id=? and status='SUSPENDED'", Integer.class, tenantId);
            if (suspended != null && suspended > 0) return ResponseEntity.status(403).body(Map.of("code", "TENANT_SUSPENDED"));
        }
        jdbc.update("update users set failed_logins=0, locked_until=null, last_login_at=now() where id=?", id);
        String access = jwtService.accessToken(id, role, tenantId);
        String refresh = UUID.randomUUID().toString() + UUID.randomUUID();
        jdbc.update("insert into refresh_tokens(user_id, token_hash, expires_at) values (?, ?, ?)", id, sha256(refresh), java.sql.Timestamp.from(Instant.now().plus(14, ChronoUnit.DAYS)));
        jdbc.update("insert into audit_log(actor, actor_role, tenant_id, action, entity, entity_id) values (?, ?, ?, 'LOGIN_SUCCESS', 'user', ?)", id, role, tenantId, id.toString());
        return ResponseEntity.ok(Map.of("accessToken", access, "refreshToken", refresh, "role", role,
                "tenantId", tenantId == null ? "" : tenantId.toString(), "mustChangePassword", mustChange));
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(@RequestBody RefreshRequest request) {
        if (request.refreshToken() == null) return ResponseEntity.status(401).build();
        String hash = sha256(request.refreshToken());
        var rows = jdbc.query("select rt.id, rt.user_id, u.tenant_id, u.role from refresh_tokens rt join users u on u.id=rt.user_id where rt.token_hash=? and rt.revoked_at is null and rt.expires_at>now() limit 1",
                rs -> rs.next() ? new Object[]{rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class), rs.getObject("tenant_id", UUID.class), rs.getString("role")} : null, hash);
        if (rows == null) return ResponseEntity.status(401).build();
        UUID tokenId = (UUID) rows[0];
        UUID userId = (UUID) rows[1];
        UUID tenantId = (UUID) rows[2];
        String role = (String) rows[3];
        jdbc.update("update refresh_tokens set revoked_at=now() where id=?", tokenId);
        String refresh = UUID.randomUUID().toString() + UUID.randomUUID();
        jdbc.update("insert into refresh_tokens(user_id, token_hash, expires_at) values (?, ?, ?)", userId, sha256(refresh), java.sql.Timestamp.from(Instant.now().plus(14, ChronoUnit.DAYS)));
        return ResponseEntity.ok(Map.of("accessToken", jwtService.accessToken(userId, role, tenantId), "refreshToken", refresh));
    }

    private ResponseEntity<?> invalidLogin(String code) {
        return ResponseEntity.status(401).body(Map.of("code", code == null ? "INVALID_CREDENTIALS" : code));
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
