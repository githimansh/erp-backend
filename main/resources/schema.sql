CREATE TABLE IF NOT EXISTS erp_record (
                                          id VARCHAR(80) PRIMARY KEY,
    module_key VARCHAR(60) NOT NULL,
    record_key VARCHAR(120) NOT NULL,
    payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(module_key, record_key)
    );
CREATE INDEX IF NOT EXISTS idx_erp_record_module ON erp_record(module_key);

-- Phase 2: transactional POS invoices and stock movement ledger
CREATE TABLE IF NOT EXISTS pos_invoice (
                                           id BIGSERIAL PRIMARY KEY,
                                           invoice_no VARCHAR(80) NOT NULL UNIQUE,
    customer_name VARCHAR(180) NOT NULL,
    customer_phone VARCHAR(30),
    subtotal NUMERIC(14,2) NOT NULL CHECK (subtotal >= 0),
    discount NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (discount >= 0),
    tax_total NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (tax_total >= 0),
    grand_total NUMERIC(14,2) NOT NULL CHECK (grand_total >= 0),
    paid_amount NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (paid_amount >= 0),
    due_amount NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (due_amount >= 0),
    include_gst BOOLEAN NOT NULL DEFAULT TRUE,
    payment_method VARCHAR(40) NOT NULL,
    items_payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
ALTER TABLE pos_invoice ADD COLUMN IF NOT EXISTS customer_phone VARCHAR(30);
ALTER TABLE pos_invoice ADD COLUMN IF NOT EXISTS paid_amount NUMERIC(14,2) NOT NULL DEFAULT 0;
ALTER TABLE pos_invoice ADD COLUMN IF NOT EXISTS due_amount NUMERIC(14,2) NOT NULL DEFAULT 0;
ALTER TABLE pos_invoice ADD COLUMN IF NOT EXISTS include_gst BOOLEAN NOT NULL DEFAULT TRUE;
UPDATE pos_invoice SET paid_amount = grand_total, due_amount = 0 WHERE paid_amount = 0 AND due_amount = 0;
CREATE INDEX IF NOT EXISTS idx_pos_invoice_created_at ON pos_invoice(created_at DESC);
CREATE TABLE IF NOT EXISTS stock_ledger (
                                            id BIGSERIAL PRIMARY KEY,
                                            product_id VARCHAR(120) NOT NULL,
    product_name VARCHAR(240) NOT NULL,
    movement_type VARCHAR(40) NOT NULL,
    quantity NUMERIC(14,3) NOT NULL,
    reference_no VARCHAR(100),
    note VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_stock_ledger_product_created ON stock_ledger(product_id, created_at DESC);

-- Phase 3: supplier purchasing, goods receipt and supplier settlement
CREATE TABLE IF NOT EXISTS purchase_order (
                                              id BIGSERIAL PRIMARY KEY,
                                              purchase_no VARCHAR(80) NOT NULL UNIQUE,
    supplier_id VARCHAR(120) NOT NULL,
    supplier_name VARCHAR(240) NOT NULL,
    supplier_invoice_no VARCHAR(100),
    order_date DATE NOT NULL DEFAULT CURRENT_DATE,
    status VARCHAR(30) NOT NULL DEFAULT 'ORDERED',
    subtotal NUMERIC(14,2) NOT NULL CHECK (subtotal >= 0),
    tax_total NUMERIC(14,2) NOT NULL CHECK (tax_total >= 0),
    grand_total NUMERIC(14,2) NOT NULL CHECK (grand_total >= 0),
    paid_amount NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (paid_amount >= 0),
    due_amount NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (due_amount >= 0),
    include_gst BOOLEAN NOT NULL DEFAULT TRUE,
    received_at TIMESTAMPTZ,
    items_payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_purchase_order_supplier ON purchase_order(supplier_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_purchase_order_status ON purchase_order(status);

CREATE TABLE IF NOT EXISTS supplier_ledger (
                                               id BIGSERIAL PRIMARY KEY,
                                               supplier_id VARCHAR(120) NOT NULL,
    supplier_name VARCHAR(240) NOT NULL,
    entry_type VARCHAR(30) NOT NULL CHECK (entry_type IN ('PURCHASE','PAYMENT','PURCHASE_RETURN','OPENING_BALANCE')),
    debit NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (debit >= 0),
    credit NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (credit >= 0),
    reference_no VARCHAR(100),
    note VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_supplier_ledger_supplier ON supplier_ledger(supplier_id, created_at DESC);

CREATE TABLE IF NOT EXISTS supplier_payment (
                                                id BIGSERIAL PRIMARY KEY,
                                                payment_no VARCHAR(80) NOT NULL UNIQUE,
    supplier_id VARCHAR(120) NOT NULL,
    supplier_name VARCHAR(240) NOT NULL,
    amount NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    payment_method VARCHAR(30) NOT NULL,
    reference_no VARCHAR(100),
    notes VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_supplier_payment_supplier ON supplier_payment(supplier_id, created_at DESC);

-- Phase 4: sales returns, customer account ledger and GST tax invoices
CREATE TABLE IF NOT EXISTS sales_return (
                                            id BIGSERIAL PRIMARY KEY,
                                            return_no VARCHAR(80) NOT NULL UNIQUE,
    invoice_no VARCHAR(80) NOT NULL REFERENCES pos_invoice(invoice_no),
    customer_name VARCHAR(180) NOT NULL,
    customer_phone VARCHAR(30),
    reason VARCHAR(500),
    refund_method VARCHAR(30) NOT NULL,
    refund_amount NUMERIC(14,2) NOT NULL CHECK (refund_amount >= 0),
    status VARCHAR(24) NOT NULL DEFAULT 'COMPLETED',
    items_payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_sales_return_invoice ON sales_return(invoice_no, created_at DESC);
CREATE TABLE IF NOT EXISTS sales_return_item (
                                                 id BIGSERIAL PRIMARY KEY,
                                                 return_no VARCHAR(80) NOT NULL REFERENCES sales_return(return_no),
    invoice_no VARCHAR(80) NOT NULL,
    product_id VARCHAR(120) NOT NULL,
    product_name VARCHAR(240) NOT NULL,
    quantity NUMERIC(14,3) NOT NULL CHECK (quantity > 0),
    refund_amount NUMERIC(14,2) NOT NULL CHECK (refund_amount >= 0)
    );
CREATE INDEX IF NOT EXISTS idx_sales_return_item_invoice_product ON sales_return_item(invoice_no, product_id);
CREATE TABLE IF NOT EXISTS customer_ledger (
                                               id BIGSERIAL PRIMARY KEY,
                                               customer_id VARCHAR(120) NOT NULL,
    customer_name VARCHAR(240) NOT NULL,
    entry_type VARCHAR(32) NOT NULL CHECK (entry_type IN ('CREDIT_SALE','PAYMENT','SALES_RETURN_CREDIT','OPENING_BALANCE','ADJUSTMENT')),
    debit NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (debit >= 0),
    credit NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (credit >= 0),
    reference_no VARCHAR(100),
    payment_method VARCHAR(30),
    note VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_customer_ledger_customer ON customer_ledger(customer_id, created_at DESC);
CREATE TABLE IF NOT EXISTS gst_tax_invoice (
                                               id BIGSERIAL PRIMARY KEY,
                                               invoice_no VARCHAR(80) NOT NULL UNIQUE REFERENCES pos_invoice(invoice_no),
    seller_gstin VARCHAR(20),
    buyer_gstin VARCHAR(20),
    place_of_supply VARCHAR(120),
    supply_type VARCHAR(12) NOT NULL CHECK (supply_type IN ('INTRA','INTER')),
    taxable_value NUMERIC(14,2) NOT NULL,
    cgst NUMERIC(14,2) NOT NULL DEFAULT 0,
    sgst NUMERIC(14,2) NOT NULL DEFAULT 0,
    igst NUMERIC(14,2) NOT NULL DEFAULT 0,
    total_tax NUMERIC(14,2) NOT NULL,
    invoice_total NUMERIC(14,2) NOT NULL,
    payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );


-- Phase 5: operating expenses, double-entry accounting, financial statements and GST registers
CREATE TABLE IF NOT EXISTS chart_of_account (
                                                account_code VARCHAR(60) PRIMARY KEY,
    account_name VARCHAR(180) NOT NULL,
    account_type VARCHAR(20) NOT NULL CHECK (account_type IN ('ASSET','LIABILITY','EQUITY','INCOME','EXPENSE')),
    is_system BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );

CREATE TABLE IF NOT EXISTS journal_entry (
                                             id BIGSERIAL PRIMARY KEY,
                                             journal_no VARCHAR(100) NOT NULL UNIQUE,
    journal_date DATE NOT NULL DEFAULT CURRENT_DATE,
    memo VARCHAR(500),
    total_debit NUMERIC(16,2) NOT NULL CHECK (total_debit >= 0),
    total_credit NUMERIC(16,2) NOT NULL CHECK (total_credit >= 0),
    source_reference VARCHAR(120) UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (total_debit = total_credit)
    );
CREATE INDEX IF NOT EXISTS idx_journal_entry_date ON journal_entry(journal_date DESC);

CREATE TABLE IF NOT EXISTS journal_line (
                                            id BIGSERIAL PRIMARY KEY,
                                            journal_id BIGINT NOT NULL REFERENCES journal_entry(id) ON DELETE CASCADE,
    account_code VARCHAR(60) NOT NULL REFERENCES chart_of_account(account_code),
    debit NUMERIC(16,2) NOT NULL DEFAULT 0 CHECK (debit >= 0),
    credit NUMERIC(16,2) NOT NULL DEFAULT 0 CHECK (credit >= 0),
    CHECK ((debit > 0 AND credit = 0) OR (credit > 0 AND debit = 0))
    );
CREATE INDEX IF NOT EXISTS idx_journal_line_account ON journal_line(account_code,journal_id);

CREATE TABLE IF NOT EXISTS expense_entry (
                                             id BIGSERIAL PRIMARY KEY,
                                             expense_no VARCHAR(100) NOT NULL UNIQUE,
    expense_date DATE NOT NULL DEFAULT CURRENT_DATE,
    category VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    amount NUMERIC(16,2) NOT NULL CHECK (amount > 0),
    payment_method VARCHAR(30) NOT NULL DEFAULT 'CASH',
    reference_no VARCHAR(120),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_expense_entry_date ON expense_entry(expense_date DESC);

CREATE TABLE IF NOT EXISTS gst_hsn_rate (
                                            hsn_sac VARCHAR(30) PRIMARY KEY,
    description VARCHAR(300) NOT NULL DEFAULT '',
    gst_rate NUMERIC(5,2) NOT NULL CHECK (gst_rate >= 0 AND gst_rate <= 100),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );

CREATE TABLE IF NOT EXISTS gst_credit_debit_note (
                                                     id BIGSERIAL PRIMARY KEY,
                                                     note_no VARCHAR(100) NOT NULL UNIQUE,
    note_type VARCHAR(12) NOT NULL CHECK (note_type IN ('CREDIT','DEBIT')),
    invoice_no VARCHAR(80) NOT NULL REFERENCES gst_tax_invoice(invoice_no),
    note_date DATE NOT NULL DEFAULT CURRENT_DATE,
    reason VARCHAR(500),
    taxable_value NUMERIC(14,2) NOT NULL CHECK (taxable_value >= 0),
    tax_amount NUMERIC(14,2) NOT NULL CHECK (tax_amount >= 0),
    total_amount NUMERIC(14,2) NOT NULL CHECK (total_amount >= 0),
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_gst_note_date ON gst_credit_debit_note(note_date DESC);

-- Phase 6: integrated accounting controls, opening balances, reconciliation and audit
CREATE TABLE IF NOT EXISTS accounting_period (
                                                 id BIGSERIAL PRIMARY KEY,
                                                 period_name VARCHAR(100) NOT NULL,
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','CLOSED')),
    closed_by VARCHAR(120),
    closed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (period_end >= period_start),
    UNIQUE(period_start, period_end)
    );
CREATE INDEX IF NOT EXISTS idx_accounting_period_dates ON accounting_period(period_start, period_end, status);

CREATE TABLE IF NOT EXISTS bank_statement_line (
                                                   id BIGSERIAL PRIMARY KEY,
                                                   account_code VARCHAR(60) NOT NULL DEFAULT 'BANK' REFERENCES chart_of_account(account_code),
    statement_date DATE NOT NULL,
    description VARCHAR(500),
    reference_no VARCHAR(120),
    amount NUMERIC(16,2) NOT NULL CHECK (amount <> 0),
    matched_journal_id BIGINT REFERENCES journal_entry(id),
    match_status VARCHAR(16) NOT NULL DEFAULT 'UNMATCHED' CHECK (match_status IN ('MATCHED','UNMATCHED','IGNORED')),
    imported_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(account_code, statement_date, reference_no, amount)
    );
CREATE INDEX IF NOT EXISTS idx_bank_statement_status ON bank_statement_line(match_status, statement_date);

CREATE TABLE IF NOT EXISTS audit_event (
                                           id BIGSERIAL PRIMARY KEY,
                                           action_type VARCHAR(80) NOT NULL,
    entity_type VARCHAR(80) NOT NULL,
    entity_reference VARCHAR(140),
    details JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_audit_event_created ON audit_event(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_event_entity ON audit_event(entity_type, entity_reference);

CREATE UNIQUE INDEX IF NOT EXISTS uq_bank_statement_matched_journal ON bank_statement_line(matched_journal_id) WHERE matched_journal_id IS NOT NULL;


-- Phase 7: business intelligence, multi-store operations, branch stock transfers and loyalty
CREATE TABLE IF NOT EXISTS erp_store_inventory (
                                                   id BIGSERIAL PRIMARY KEY,
                                                   store_code VARCHAR(40) NOT NULL,
    product_id VARCHAR(120) NOT NULL,
    product_name VARCHAR(240) NOT NULL,
    quantity NUMERIC(14,3) NOT NULL DEFAULT 0 CHECK (quantity >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(store_code, product_id)
    );
CREATE INDEX IF NOT EXISTS idx_erp_store_inventory_store ON erp_store_inventory(store_code, product_name);

CREATE TABLE IF NOT EXISTS erp_stock_transfer (
                                                  id BIGSERIAL PRIMARY KEY,
                                                  transfer_no VARCHAR(80) NOT NULL UNIQUE,
    source_store VARCHAR(40) NOT NULL,
    destination_store VARCHAR(40) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','IN_TRANSIT','RECEIVED')),
    note VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    dispatched_at TIMESTAMPTZ,
    received_at TIMESTAMPTZ,
    CHECK (source_store <> destination_store)
    );
CREATE INDEX IF NOT EXISTS idx_erp_stock_transfer_status ON erp_stock_transfer(status, created_at DESC);

CREATE TABLE IF NOT EXISTS erp_stock_transfer_line (
                                                       id BIGSERIAL PRIMARY KEY,
                                                       transfer_id BIGINT NOT NULL REFERENCES erp_stock_transfer(id),
    product_id VARCHAR(120) NOT NULL,
    product_name VARCHAR(240) NOT NULL,
    quantity NUMERIC(14,3) NOT NULL CHECK (quantity > 0)
    );
CREATE INDEX IF NOT EXISTS idx_erp_stock_transfer_line_transfer ON erp_stock_transfer_line(transfer_id);

CREATE TABLE IF NOT EXISTS erp_phase7_stock_movement (
                                                         id BIGSERIAL PRIMARY KEY,
                                                         store_code VARCHAR(40) NOT NULL,
    product_id VARCHAR(120) NOT NULL,
    product_name VARCHAR(240) NOT NULL,
    movement_type VARCHAR(32) NOT NULL,
    quantity NUMERIC(14,3) NOT NULL,
    reference_no VARCHAR(100),
    note VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_erp_phase7_stock_movement_store ON erp_phase7_stock_movement(store_code, created_at DESC);

CREATE TABLE IF NOT EXISTS erp_loyalty_ledger (
                                                  id BIGSERIAL PRIMARY KEY,
                                                  customer_key VARCHAR(120) NOT NULL,
    customer_name VARCHAR(240) NOT NULL,
    entry_type VARCHAR(20) NOT NULL CHECK (entry_type IN ('EARN','REDEEM','ADJUST')),
    points BIGINT NOT NULL CHECK (points <> 0),
    reference_no VARCHAR(100),
    note VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_erp_loyalty_customer ON erp_loyalty_ledger(customer_key, created_at DESC);

CREATE TABLE IF NOT EXISTS erp_phase7_audit (
                                                id BIGSERIAL PRIMARY KEY,
                                                action_type VARCHAR(60) NOT NULL,
    entity_type VARCHAR(60) NOT NULL,
    entity_reference VARCHAR(120),
    details JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_erp_phase7_audit_created ON erp_phase7_audit(created_at DESC);


-- Phase 8: secured role permissions, branch-aware POS, loyalty redemption,
-- branch profitability and operational notifications.
CREATE TABLE IF NOT EXISTS erp_role (
                                        role_code VARCHAR(50) PRIMARY KEY,
    role_name VARCHAR(120) NOT NULL,
    description VARCHAR(300),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE TABLE IF NOT EXISTS erp_permission (
                                              permission_code VARCHAR(80) PRIMARY KEY,
    permission_name VARCHAR(160) NOT NULL,
    module_key VARCHAR(60) NOT NULL
    );
CREATE TABLE IF NOT EXISTS erp_role_permission (
                                                   role_code VARCHAR(50) NOT NULL REFERENCES erp_role(role_code) ON DELETE CASCADE,
    permission_code VARCHAR(80) NOT NULL REFERENCES erp_permission(permission_code) ON DELETE CASCADE,
    PRIMARY KEY(role_code, permission_code)
    );
CREATE TABLE IF NOT EXISTS erp_user_role (
                                             username VARCHAR(180) PRIMARY KEY,
    role_code VARCHAR(50) NOT NULL REFERENCES erp_role(role_code),
    store_code VARCHAR(40),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );

INSERT INTO erp_role(role_code,role_name,description) VALUES
                                                          ('ADMIN','Administrator','Full ERP administration'),
                                                          ('STORE_MANAGER','Store Manager','Manage one assigned store'),
                                                          ('CASHIER','Cashier','POS checkout and customer loyalty'),
                                                          ('INVENTORY','Inventory Operator','Manage stock and transfers'),
                                                          ('ACCOUNTANT','Accountant','View financial reports and accounting')
    ON CONFLICT(role_code) DO NOTHING;

INSERT INTO erp_permission(permission_code,permission_name,module_key) VALUES
                                                                           ('DASHBOARD_VIEW','View dashboard','dashboard'),
                                                                           ('POS_CHECKOUT','Process POS checkout','pos'),
                                                                           ('INVENTORY_MANAGE','Manage branch inventory','inventory'),
                                                                           ('PURCHASE_MANAGE','Manage purchases','purchases'),
                                                                           ('ACCOUNTING_VIEW','View accounting and profitability','accounting'),
                                                                           ('USER_MANAGE','Manage roles and user assignments','users'),
                                                                           ('BRANCH_MANAGE','Manage branches and branch reports','stores'),
                                                                           ('LOYALTY_MANAGE','Manage customer loyalty','customers'),
                                                                           ('ALERTS_MANAGE','Manage operational alerts','notifications'),
                                                                           ('BARCODE_PRINT','Print barcode labels','products')
    ON CONFLICT(permission_code) DO NOTHING;

INSERT INTO erp_role_permission(role_code,permission_code)
SELECT 'ADMIN',permission_code FROM erp_permission
    ON CONFLICT DO NOTHING;
INSERT INTO erp_role_permission(role_code,permission_code) VALUES
                                                               ('STORE_MANAGER','DASHBOARD_VIEW'),('STORE_MANAGER','POS_CHECKOUT'),
                                                               ('STORE_MANAGER','INVENTORY_MANAGE'),('STORE_MANAGER','PURCHASE_MANAGE'),
                                                               ('STORE_MANAGER','ACCOUNTING_VIEW'),('STORE_MANAGER','LOYALTY_MANAGE'),
                                                               ('STORE_MANAGER','ALERTS_MANAGE'),('STORE_MANAGER','BARCODE_PRINT'),
                                                               ('CASHIER','DASHBOARD_VIEW'),('CASHIER','POS_CHECKOUT'),('CASHIER','LOYALTY_MANAGE'),
                                                               ('INVENTORY','DASHBOARD_VIEW'),('INVENTORY','INVENTORY_MANAGE'),
                                                               ('INVENTORY','BRANCH_MANAGE'),('INVENTORY','BARCODE_PRINT'),
                                                               ('ACCOUNTANT','DASHBOARD_VIEW'),('ACCOUNTANT','ACCOUNTING_VIEW')
    ON CONFLICT DO NOTHING;

CREATE TABLE IF NOT EXISTS erp_branch_pos_invoice (
                                                      id BIGSERIAL PRIMARY KEY,
                                                      invoice_no VARCHAR(90) NOT NULL UNIQUE,
    store_code VARCHAR(40) NOT NULL,
    cashier_username VARCHAR(180) NOT NULL,
    customer_name VARCHAR(180) NOT NULL,
    customer_phone VARCHAR(30),
    customer_key VARCHAR(120),
    subtotal NUMERIC(16,2) NOT NULL CHECK(subtotal >= 0),
    discount NUMERIC(16,2) NOT NULL DEFAULT 0 CHECK(discount >= 0),
    tax_total NUMERIC(16,2) NOT NULL DEFAULT 0 CHECK(tax_total >= 0),
    loyalty_redeemed BIGINT NOT NULL DEFAULT 0 CHECK(loyalty_redeemed >= 0),
    grand_total NUMERIC(16,2) NOT NULL CHECK(grand_total >= 0),
    payment_method VARCHAR(40) NOT NULL,
    items_payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_branch_pos_store_date ON erp_branch_pos_invoice(store_code,created_at DESC);

CREATE TABLE IF NOT EXISTS erp_phase8_notification (
                                                       id BIGSERIAL PRIMARY KEY,
                                                       notification_key VARCHAR(180) NOT NULL UNIQUE,
    store_code VARCHAR(40),
    notification_type VARCHAR(40) NOT NULL,
    title VARCHAR(180) NOT NULL,
    message VARCHAR(600) NOT NULL,
    severity VARCHAR(16) NOT NULL DEFAULT 'INFO' CHECK(severity IN ('INFO','WARNING','CRITICAL')),
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMPTZ
    );
CREATE INDEX IF NOT EXISTS idx_phase8_notification_store ON erp_phase8_notification(store_code,is_read,created_at DESC);

CREATE TABLE IF NOT EXISTS erp_barcode_label_job (
                                                     id BIGSERIAL PRIMARY KEY,
                                                     job_no VARCHAR(80) NOT NULL UNIQUE,
    store_code VARCHAR(40),
    product_id VARCHAR(120) NOT NULL,
    barcode VARCHAR(120) NOT NULL,
    copies INTEGER NOT NULL CHECK(copies BETWEEN 1 AND 500),
    created_by VARCHAR(180) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );


-- Phase 9: system-wide audit, scheduled stock alerts and protected snapshots.
CREATE TABLE IF NOT EXISTS erp_phase9_audit_event (
                                                      id BIGSERIAL PRIMARY KEY,
                                                      username VARCHAR(180) NOT NULL,
    action_type VARCHAR(80) NOT NULL,
    http_method VARCHAR(12),
    request_path VARCHAR(600),
    response_status INTEGER,
    ip_address VARCHAR(64),
    entity_type VARCHAR(80),
    entity_reference VARCHAR(180),
    details JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_phase9_audit_created ON erp_phase9_audit_event(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_phase9_audit_user ON erp_phase9_audit_event(username,created_at DESC);

CREATE TABLE IF NOT EXISTS erp_phase9_backup (
                                                 id BIGSERIAL PRIMARY KEY,
                                                 backup_name VARCHAR(180) NOT NULL,
    created_by VARCHAR(180) NOT NULL,
    snapshot_data JSONB NOT NULL,
    table_count INTEGER NOT NULL,
    record_count BIGINT NOT NULL,
    backup_size_bytes BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_phase9_backup_created ON erp_phase9_backup(created_at DESC);

INSERT INTO erp_permission(permission_code,permission_name,module_key) VALUES
                                                                           ('PRODUCT_VIEW','View products and categories','products'),
                                                                           ('PRODUCT_MANAGE','Create and manage products and categories','products'),
                                                                           ('CUSTOMER_VIEW','View customers','customers'),
                                                                           ('CUSTOMER_MANAGE','Manage customers and customer accounts','customers'),
                                                                           ('SALES_VIEW','View sales and invoices','sales'),
                                                                           ('EXPENSE_MANAGE','Manage expenses','expenses'),
                                                                           ('BACKUP_MANAGE','Create and export database snapshots','system'),
                                                                           ('AUDIT_VIEW','View system audit trail','system')
    ON CONFLICT(permission_code) DO NOTHING;

INSERT INTO erp_role_permission(role_code,permission_code)
SELECT 'ADMIN',permission_code FROM erp_permission
    ON CONFLICT DO NOTHING;

INSERT INTO erp_role_permission(role_code,permission_code) VALUES
                                                               ('STORE_MANAGER','PRODUCT_VIEW'),('STORE_MANAGER','PRODUCT_MANAGE'),
                                                               ('STORE_MANAGER','CUSTOMER_VIEW'),('STORE_MANAGER','CUSTOMER_MANAGE'),
                                                               ('STORE_MANAGER','SALES_VIEW'),('STORE_MANAGER','EXPENSE_MANAGE'),
                                                               ('CASHIER','PRODUCT_VIEW'),('CASHIER','CUSTOMER_VIEW'),('CASHIER','SALES_VIEW'),
                                                               ('INVENTORY','PRODUCT_VIEW'),('INVENTORY','PRODUCT_MANAGE'),
                                                               ('ACCOUNTANT','SALES_VIEW'),('ACCOUNTANT','EXPENSE_MANAGE'),
                                                               ('ACCOUNTANT','CUSTOMER_VIEW')
    ON CONFLICT DO NOTHING;


-- Phase 10: native PostgreSQL backup job metadata and production readiness.
-- Apply once to the existing Retail ERP PostgreSQL database.
CREATE TABLE IF NOT EXISTS erp_phase10_backup_job (
                                                      id BIGSERIAL PRIMARY KEY,
                                                      backup_name VARCHAR(220) NOT NULL,
    file_path TEXT NOT NULL,
    created_by VARCHAR(180) NOT NULL,
    status VARCHAR(24) NOT NULL CHECK (status IN ('RUNNING','COMPLETED','FAILED')),
    file_size_bytes BIGINT NOT NULL DEFAULT 0,
    sha256_checksum CHAR(64),
    started_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
    );
CREATE INDEX IF NOT EXISTS idx_phase10_backup_created
    ON erp_phase10_backup_job(created_at DESC);
INSERT INTO erp_permission(permission_code,permission_name,module_key)
VALUES ('PHASE10_ADMIN','Manage production backups and readiness','system')
    ON CONFLICT(permission_code) DO NOTHING;
INSERT INTO erp_role_permission(role_code,permission_code)
SELECT 'ADMIN','PHASE10_ADMIN'
    ON CONFLICT DO NOTHING;


CREATE SEQUENCE IF NOT EXISTS retail_product_seq START WITH 1000001 MAXVALUE 9999999 NO CYCLE;

CREATE SEQUENCE IF NOT EXISTS retail_invoice_seq START WITH 2000001 MAXVALUE 9999999 NO CYCLE;
CREATE INDEX IF NOT EXISTS idx_sales_return_created_at ON sales_return(created_at);
CREATE INDEX IF NOT EXISTS idx_stock_ledger_created_at ON stock_ledger(created_at);
CREATE INDEX IF NOT EXISTS idx_purchase_order_received_at ON purchase_order(received_at);

ALTER TABLE sales_return ADD COLUMN IF NOT EXISTS due_applied NUMERIC(14,2) NOT NULL DEFAULT 0
    CHECK (due_applied >= 0 AND due_applied <= refund_amount);
