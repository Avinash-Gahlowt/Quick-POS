package com.pos.tenancy;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/platform/tenants")
public class TenantController {
    private final JdbcTemplate jdbc;

    public TenantController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record CreateTenantRequest(String businessName, String legalName, String gstin, String stateCode,
                                      String address, String phone, String email, String timezone,
                                      String fssaiNo, String taxMode) {}

    @PostMapping
    public ResponseEntity<?> create(@RequestBody CreateTenantRequest request, HttpServletRequest http) {
        String state = request.stateCode();
        if (!GstinValidator.isValid(request.gstin(), state)) {
            return ResponseEntity.badRequest().body(Map.of("code", "INVALID_GSTIN"));
        }
        if (request.businessName() == null || request.businessName().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("code", "INVALID_BUSINESS_NAME"));
        }
        UUID id = UUID.randomUUID();
        String slug = request.businessName().trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (jdbc.queryForObject("select count(*) from tenants where slug=?", Integer.class, slug) > 0) slug += "-" + id.toString().substring(0, 8);
        jdbc.update("""
                insert into tenants(id, name, legal_name, gstin, state_code, address, phone, email, fssai_no, timezone, tax_mode, status, slug)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?)
                """, id, request.businessName(), request.legalName(), request.gstin().toUpperCase(Locale.ROOT), state,
                request.address(), request.phone(), request.email(), request.fssaiNo(),
                request.timezone() == null ? "Asia/Kolkata" : request.timezone(),
                request.taxMode() == null ? "INCLUSIVE" : request.taxMode(), slug);
        jdbc.update("insert into audit_log(actor, actor_role, tenant_id, action, entity, entity_id, after_data) values (?, 'SUPER_ADMIN', ?, 'TENANT_CREATE', 'tenant', ?, to_jsonb(?::text))",
                http.getAttribute("actorId"), id, id.toString(), request.businessName());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id, "slug", slug, "status", "ACTIVE"));
    }

    @GetMapping
    public ResponseEntity<?> listTenants(@RequestParam(required=false) String status,
                                         @RequestParam(required=false) String query) {
        String sql = "select id, name, status, created_at, email from tenants where (? is null or status=?::varchar) and (? is null or lower(name) like '%'||lower(?)||'%') order by created_at desc";
        var rows = jdbc.query(sql, (rs, row) -> Map.of(
                "id", rs.getObject("id", UUID.class).toString(),
                "name", rs.getString("name"),
                "status", rs.getString("status"),
                "email", rs.getString("email") == null ? "" : rs.getString("email")
        ), status, status, query, query);
        return ResponseEntity.ok(rows);
    }

    @PostMapping("/{id}/suspend")
    public ResponseEntity<?> suspend(@PathVariable UUID id) {
        int updated = jdbc.update("update tenants set status='SUSPENDED' where id=?", id);
        return updated == 1 ? ResponseEntity.ok(Map.of("id", id, "status", "SUSPENDED")) : ResponseEntity.notFound().build();
    }

    @PostMapping("/{id}/reactivate")
    public ResponseEntity<?> reactivate(@PathVariable UUID id) {
        int updated = jdbc.update("update tenants set status='ACTIVE' where id=?", id);
        return updated == 1 ? ResponseEntity.ok(Map.of("id", id, "status", "ACTIVE")) : ResponseEntity.notFound().build();
    }
}
