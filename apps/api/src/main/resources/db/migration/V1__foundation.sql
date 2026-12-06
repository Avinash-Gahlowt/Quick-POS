CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE tenants (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(160) NOT NULL,
    legal_name VARCHAR(160) NOT NULL,
    gstin VARCHAR(15),
    state_code VARCHAR(2),
    address TEXT,
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    tax_mode VARCHAR(10) NOT NULL DEFAULT 'INCLUSIVE' CHECK (tax_mode IN ('INCLUSIVE','EXCLUSIVE')),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','SUSPENDED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE outlets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id),
    code CHAR(4) NOT NULL,
    name VARCHAR(160) NOT NULL,
    type_line VARCHAR(160),
    address TEXT,
    phone VARCHAR(20),
    gstin_override VARCHAR(15),
    fssai_no VARCHAR(14),
    footer_text TEXT,
    paper_width VARCHAR(2) NOT NULL DEFAULT '80' CHECK (paper_width IN ('58','80')),
    token_prefix VARCHAR(1),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    UNIQUE (tenant_id, code),
    UNIQUE (tenant_id, id)
);

CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID REFERENCES tenants(id),
    role VARCHAR(20) NOT NULL CHECK (role IN ('SUPER_ADMIN','TENANT_ADMIN','BILLER')),
    email VARCHAR(254),
    username VARCHAR(80),
    credential_hash TEXT NOT NULL,
    must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
    failed_logins INTEGER NOT NULL DEFAULT 0,
    locked_until TIMESTAMPTZ,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    last_login_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, email),
    UNIQUE (tenant_id, username)
);

CREATE TABLE categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id),
    outlet_id UUID NOT NULL REFERENCES outlets(id),
    name VARCHAR(120) NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    UNIQUE (tenant_id, outlet_id, name)
);

CREATE TABLE items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id),
    outlet_id UUID NOT NULL REFERENCES outlets(id),
    category_id UUID NOT NULL REFERENCES categories(id),
    name VARCHAR(160) NOT NULL,
    description TEXT,
    diet_type VARCHAR(10) NOT NULL CHECK (diet_type IN ('VEG','NON_VEG','EGG')),
    gst_rate INTEGER NOT NULL CHECK (gst_rate IN (0,5,12,18)),
    hsn_code VARCHAR(20) NOT NULL,
    short_code VARCHAR(20),
    display_order INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
);

CREATE TABLE item_portions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id),
    outlet_id UUID NOT NULL REFERENCES outlets(id),
    item_id UUID NOT NULL REFERENCES items(id),
    label VARCHAR(80) NOT NULL,
    price_paise BIGINT NOT NULL CHECK (price_paise >= 0),
    is_available BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (item_id, label)
);

CREATE TABLE bills (
    id UUID NOT NULL,
    tenant_id UUID NOT NULL REFERENCES tenants(id),
    outlet_id UUID NOT NULL REFERENCES outlets(id),
    invoice_no VARCHAR(16) NOT NULL,
    token_no BIGINT NOT NULL,
    token_prefix VARCHAR(1),
    business_date DATE NOT NULL,
    biller_id UUID NOT NULL REFERENCES users(id),
    biller_name VARCHAR(160) NOT NULL,
    customer_name VARCHAR(80),
    payment_mode VARCHAR(4) NOT NULL CHECK (payment_mode IN ('CASH','UPI','CARD')),
    tendered_paise BIGINT,
    change_paise BIGINT,
    taxable_paise BIGINT NOT NULL,
    tax_paise BIGINT NOT NULL,
    total_paise BIGINT NOT NULL,
    status VARCHAR(10) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','VOID')),
    voided_by UUID,
    voided_at TIMESTAMPTZ,
    void_reason_category VARCHAR(30),
    void_reason TEXT,
    reprint_count INTEGER NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(128),
    outlet_snapshot JSONB NOT NULL,
    bill_snapshot JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (id, created_at),
    UNIQUE (tenant_id, outlet_id, invoice_no, created_at),
    UNIQUE (outlet_id, business_date, token_no, created_at),
    UNIQUE (tenant_id, outlet_id, idempotency_key, created_at)
) PARTITION BY RANGE (created_at);

CREATE TABLE bills_default PARTITION OF bills DEFAULT;

CREATE TABLE bill_lines (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id),
    bill_id UUID NOT NULL,
    name_snapshot VARCHAR(160) NOT NULL,
    portion_snapshot VARCHAR(80) NOT NULL,
    hsn_code VARCHAR(20) NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 99),
    unit_price_paise BIGINT NOT NULL,
    gst_rate INTEGER NOT NULL,
    line_total_paise BIGINT NOT NULL,
    note VARCHAR(60)
);

CREATE TABLE bill_tax_summary (
    bill_id UUID NOT NULL,
    gst_rate INTEGER NOT NULL,
    base_paise BIGINT NOT NULL,
    cgst_paise BIGINT NOT NULL,
    sgst_paise BIGINT NOT NULL,
    PRIMARY KEY (bill_id, gst_rate)
);

CREATE TABLE counters (
    tenant_id UUID NOT NULL,
    outlet_id UUID NOT NULL,
    kind VARCHAR(16) NOT NULL CHECK (kind IN ('INVOICE','TOKEN')),
    scope VARCHAR(32) NOT NULL,
    current_value BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (tenant_id, outlet_id, kind, scope)
);

CREATE TABLE audit_log (
    id BIGSERIAL PRIMARY KEY,
    tenant_id UUID,
    actor UUID,
    actor_role VARCHAR(20),
    action VARCHAR(80) NOT NULL,
    entity VARCHAR(80) NOT NULL,
    entity_id VARCHAR(128),
    before_data JSONB,
    after_data JSONB,
    ip_address INET,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id),
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ
);

CREATE INDEX idx_outlets_tenant_status ON outlets (tenant_id, status);
CREATE INDEX idx_users_tenant_role_status ON users (tenant_id, role, status);
CREATE INDEX idx_categories_tenant_outlet ON categories (tenant_id, outlet_id);
CREATE INDEX idx_items_tenant_outlet_status ON items (tenant_id, outlet_id, status);
CREATE INDEX idx_portions_tenant_outlet_available ON item_portions (tenant_id, outlet_id, is_available);
CREATE INDEX idx_bill_lines_tenant_bill ON bill_lines (tenant_id, bill_id);
CREATE INDEX idx_audit_tenant_created ON audit_log (tenant_id, created_at DESC);

ALTER TABLE tenants ENABLE ROW LEVEL SECURITY;
ALTER TABLE outlets ENABLE ROW LEVEL SECURITY;
ALTER TABLE users ENABLE ROW LEVEL SECURITY;
ALTER TABLE categories ENABLE ROW LEVEL SECURITY;
ALTER TABLE items ENABLE ROW LEVEL SECURITY;
ALTER TABLE item_portions ENABLE ROW LEVEL SECURITY;
ALTER TABLE bills ENABLE ROW LEVEL SECURITY;
ALTER TABLE bill_lines ENABLE ROW LEVEL SECURITY;
ALTER TABLE counters ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_log ENABLE ROW LEVEL SECURITY;

CREATE OR REPLACE FUNCTION app_current_tenant_id() RETURNS UUID LANGUAGE sql STABLE AS $$
    SELECT NULLIF(current_setting('app.current_tenant_id', true), '')::UUID
$$;

CREATE POLICY tenant_isolation_tenants ON tenants
    USING (id = app_current_tenant_id()) WITH CHECK (id = app_current_tenant_id());
CREATE POLICY tenant_isolation_outlets ON outlets
    USING (tenant_id = app_current_tenant_id()) WITH CHECK (tenant_id = app_current_tenant_id());
CREATE POLICY tenant_isolation_users ON users
    USING (tenant_id IS NULL OR tenant_id = app_current_tenant_id()) WITH CHECK (tenant_id IS NULL OR tenant_id = app_current_tenant_id());
CREATE POLICY tenant_isolation_categories ON categories
    USING (tenant_id = app_current_tenant_id()) WITH CHECK (tenant_id = app_current_tenant_id());
CREATE POLICY tenant_isolation_items ON items
    USING (tenant_id = app_current_tenant_id()) WITH CHECK (tenant_id = app_current_tenant_id());
CREATE POLICY tenant_isolation_portions ON item_portions
    USING (tenant_id = app_current_tenant_id()) WITH CHECK (tenant_id = app_current_tenant_id());
CREATE POLICY tenant_isolation_bills ON bills
    USING (tenant_id = app_current_tenant_id()) WITH CHECK (tenant_id = app_current_tenant_id());
CREATE POLICY tenant_isolation_bill_lines ON bill_lines
    USING (tenant_id = app_current_tenant_id()) WITH CHECK (tenant_id = app_current_tenant_id());
CREATE POLICY tenant_isolation_counters ON counters
    USING (tenant_id = app_current_tenant_id()) WITH CHECK (tenant_id = app_current_tenant_id());
CREATE POLICY tenant_isolation_audit ON audit_log
    USING (tenant_id IS NULL OR tenant_id = app_current_tenant_id()) WITH CHECK (tenant_id IS NULL OR tenant_id = app_current_tenant_id());

CREATE OR REPLACE FUNCTION prevent_audit_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'audit_log rows are append-only';
END;
$$;
CREATE TRIGGER audit_log_no_update BEFORE UPDATE ON audit_log FOR EACH ROW EXECUTE FUNCTION prevent_audit_mutation();
CREATE TRIGGER audit_log_no_delete BEFORE DELETE ON audit_log FOR EACH ROW EXECUTE FUNCTION prevent_audit_mutation();

CREATE OR REPLACE FUNCTION prevent_bill_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.status = 'ACTIVE' AND NEW.status = 'ACTIVE' THEN
        RAISE EXCEPTION 'active bills are immutable';
    END IF;
    IF OLD.status = 'VOID' THEN
        RAISE EXCEPTION 'void bills are immutable';
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER bills_mutability BEFORE UPDATE ON bills FOR EACH ROW EXECUTE FUNCTION prevent_bill_mutation();
