package com.pos.tenancy;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;

@RestController
@RequestMapping("/outlets")
public class OutletController {
    private final JdbcTemplate jdbc;

    public OutletController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record CreateOutletRequest(String name, String typeLine, String address, String phone,
                                      String gstinOverride, String fssaiNo, String footerText,
                                      String paperWidth, String tokenPrefix) {}

    @GetMapping
    public ResponseEntity<?> list(HttpServletRequest request) {
        String tenantId = (String) request.getAttribute("tenantId");
        if (tenantId == null) return ResponseEntity.ok(List.of());
        var rows = jdbc.query("select id, code, name, status from outlets where tenant_id=?::uuid order by name",
                (rs, row) -> Map.of("id", rs.getObject("id", UUID.class).toString(), "code", rs.getString("code"),
                        "name", rs.getString("name"), "status", rs.getString("status")), UUID.fromString(tenantId));
        return ResponseEntity.ok(rows);
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody CreateOutletRequest request, HttpServletRequest http) {
        String tenantId = (String) http.getAttribute("tenantId");
        if (tenantId == null) return ResponseEntity.status(403).body(Map.of("code", "TENANT_REQUIRED"));
        if (request.name() == null || request.name().isBlank()) return ResponseEntity.badRequest().body(Map.of("code", "INVALID_OUTLET_NAME"));
        UUID tenant = UUID.fromString(tenantId);
        UUID id = UUID.randomUUID();
        String code = generateCode(id);
        for (int suffix = 0; suffix < 1000; suffix++) {
            Integer count = jdbc.queryForObject("select count(*) from outlets where tenant_id=? and code=?", Integer.class, tenant, code);
            if (count == 0) break;
            code = String.format("%04X", (Integer.parseInt(code, 16) + 1) & 0xffff);
        }
        jdbc.update("""
                insert into outlets(id, tenant_id, code, name, type_line, address, phone, gstin_override, fssai_no, footer_text, paper_width, token_prefix, status)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE')
                """, id, tenant, code, request.name(), request.typeLine(), request.address(), request.phone(),
                request.gstinOverride(), request.fssaiNo(), request.footerText(),
                request.paperWidth() == null ? "80" : request.paperWidth(), request.tokenPrefix());
        jdbc.update("insert into audit_log(actor, actor_role, tenant_id, action, entity, entity_id, after_data) values (?, 'TENANT_ADMIN', ?, 'OUTLET_CREATE', 'outlet', ?, to_jsonb(?::text))",
                http.getAttribute("actorId"), tenant, id.toString(), request.name());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id, "code", code, "status", "ACTIVE"));
    }

    private String generateCode(UUID id) {
        String alphabet = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
        String hex = id.toString().replace("-", "");
        long value = Long.parseUnsignedLong(hex.substring(0, 15), 16);
        char[] chars = new char[4];
        for (int i = 3; i >= 0; i--) {
            chars[i] = alphabet.charAt((int) (value & 31));
            value >>>= 5;
        }
        return new String(chars);
    }
}
