package in.yashNayan.Bilingsoftware.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * Repository-owned SQL operations for FinancialControls.
 * SQL statements are centralized here; service implementations contain only query keys.
 */
@Repository
@RequiredArgsConstructor
public class FinancialControlsRepository {
    private final JdbcTemplate jdbc;

    public enum Query {
        Q001,
        Q002,
        Q003,
        Q004,
        Q005,
        Q006,
        Q007,
        Q008,
        Q009,
        Q010,
        Q011,
        Q012,
        Q013,
        Q014,
        Q015,
        Q016,
        Q017,
        Q018,
        Q019,
        Q020,
        Q021,
        Q022,
        Q023,
        Q024,
        Q025,
        Q026,
        Q027;

        public String sql() {
            return switch (this) {
            case Q001 -> "SELECT COUNT(*) FROM journal_entry";
            case Q002 -> "SELECT COUNT(*) FROM bank_statement_line WHERE match_status='UNMATCHED'";
            case Q003 -> "SELECT COUNT(*) FROM accounting_period WHERE status='CLOSED'";
            case Q004 -> "SELECT invoice_no,created_at::date AS tx_date,subtotal,discount,tax_total,payment_method FROM pos_invoice ORDER BY created_at";
            case Q005 -> "SELECT purchase_no,order_date,subtotal,tax_total,grand_total FROM purchase_order WHERE status='RECEIVED' ORDER BY created_at";
            case Q006 -> "SELECT payment_no,created_at::date,amount,payment_method FROM supplier_payment ORDER BY created_at";
            case Q007 -> "SELECT id,entry_type,created_at::date,reference_no,debit,credit,payment_method FROM customer_ledger ORDER BY created_at,id";
            case Q008 -> "SELECT return_no,created_at::date,refund_amount,refund_method,COALESCE((SELECT SUM(COALESCE((x->>'taxAmount')::numeric,(x->>'refundAmount')::numeric-((x->>'unitPrice')::numeric*(x->>'quantity')::numeric))) FROM jsonb_array_elements(items_payload) x),0) AS tax_part,COALESCE((SELECT SUM(COALESCE((x->>'costPrice')::numeric,0)*(x->>'quantity')::numeric) FROM jsonb_array_elements(items_payload) x),0) AS return_cost,due_applied FROM sales_return ORDER BY created_at";
            case Q009 -> "SELECT j.journal_no,j.journal_date,j.memo,l.account_code,a.account_name,l.debit,l.credit FROM journal_entry j JOIN journal_line l ON l.journal_id=j.id JOIN chart_of_account a ON a.account_code=l.account_code WHERE j.source_reference LIKE 'OPENING-%' ORDER BY j.journal_date DESC,j.id DESC,l.id";
            case Q010 -> "SELECT COUNT(*) FROM chart_of_account WHERE account_code=?";
            case Q011 -> "INSERT INTO journal_entry(journal_no,journal_date,memo,total_debit,total_credit,source_reference) VALUES(?,?,?,?,?,?) RETURNING id";
            case Q012 -> "INSERT INTO journal_line(journal_id,account_code,debit,credit) VALUES(?,?,?,?)";
            case Q013 -> "SELECT id,statement_date,description,reference_no,amount,match_status,matched_journal_id FROM bank_statement_line ORDER BY statement_date DESC,id DESC LIMIT 1000";
            case Q014 -> "SELECT COUNT(*) FROM bank_statement_line WHERE match_status='MATCHED'";
            case Q015 -> "INSERT INTO bank_statement_line(account_code,statement_date,description,reference_no,amount) VALUES(?,?,?,?,?) ON CONFLICT(account_code,statement_date,reference_no,amount) DO NOTHING";
            case Q016 -> "SELECT id FROM bank_statement_line WHERE account_code=? AND statement_date=? AND reference_no IS NOT DISTINCT FROM ? AND amount=?";
            case Q017 -> "SELECT statement_date,amount,match_status FROM bank_statement_line WHERE id=? FOR UPDATE";
            case Q018 -> "SELECT COALESCE(SUM(l.debit-l.credit),0) FROM journal_line l JOIN journal_entry j ON j.id=l.journal_id WHERE l.account_code='BANK' AND j.id=?";
            case Q019 -> "SELECT journal_date FROM journal_entry WHERE id=?";
            case Q020 -> "UPDATE bank_statement_line SET match_status='MATCHED',matched_journal_id=? WHERE id=?";
            case Q021 -> "SELECT record_key,payload->>'name' AS name,COALESCE(NULLIF(payload->>'stock','')::numeric,0) AS stock,COALESCE(NULLIF(payload->>'costPrice','')::numeric,0) AS cost FROM erp_record WHERE module_key='products' ORDER BY payload->>'name'";
            case Q022 -> "SELECT id,period_name,period_start,period_end,status,closed_by,closed_at FROM accounting_period ORDER BY period_start DESC";
            case Q023 -> "SELECT COUNT(*) FROM accounting_period WHERE status='CLOSED' AND daterange(period_start,period_end,'[]') && daterange(?,?,'[]')";
            case Q024 -> "SELECT COUNT(*) FROM journal_entry WHERE journal_date BETWEEN ? AND ?";
            case Q025 -> "INSERT INTO accounting_period(period_name,period_start,period_end,status,closed_by,closed_at) VALUES(?,?,?,'CLOSED',?,CURRENT_TIMESTAMP) RETURNING id";
            case Q026 -> "SELECT j.id FROM journal_entry j JOIN journal_line l ON l.journal_id=j.id AND l.account_code='BANK' WHERE j.journal_date BETWEEN ? AND ? GROUP BY j.id,j.journal_date HAVING SUM(l.debit-l.credit)=? ORDER BY ABS(j.journal_date-?) LIMIT 2";
            case Q027 -> "SELECT COUNT(*) FROM journal_entry WHERE source_reference=?";
            };
        }
    }

    public int update(Query query, Object... args) {
        return jdbc.update(query.sql(), args);
    }

    public <T> T queryForObject(Query query, Class<T> type, Object... args) {
        return jdbc.queryForObject(query.sql(), type, args);
    }

    public List<Map<String, Object>> queryForList(Query query, Object... args) {
        return jdbc.queryForList(query.sql(), args);
    }

    public Map<String, Object> queryForMap(Query query, Object... args) {
        return jdbc.queryForMap(query.sql(), args);
    }

    public <T> List<T> query(Query query, RowMapper<T> mapper, Object... args) {
        return jdbc.query(query.sql(), mapper, args);
    }

    // Dynamic SQL overloads are retained only for allow-listed, runtime-composed statements.
    public int update(String sql, Object... args) {
        return jdbc.update(sql, args);
    }

    public <T> T queryForObject(String sql, Class<T> type, Object... args) {
        return jdbc.queryForObject(sql, type, args);
    }

    public List<Map<String, Object>> queryForList(String sql, Object... args) {
        return jdbc.queryForList(sql, args);
    }

    public Map<String, Object> queryForMap(String sql, Object... args) {
        return jdbc.queryForMap(sql, args);
    }

    public <T> List<T> query(String sql, RowMapper<T> mapper, Object... args) {
        return jdbc.query(sql, mapper, args);
    }
}
