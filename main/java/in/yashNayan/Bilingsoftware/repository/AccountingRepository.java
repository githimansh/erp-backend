package in.yashNayan.Bilingsoftware.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * Repository-owned SQL operations for Accounting.
 * SQL statements are centralized here; service implementations contain only query keys.
 */
@Repository
@RequiredArgsConstructor
public class AccountingRepository {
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
        Q017;

        public String sql() {
            return switch (this) {
            case Q001 -> "INSERT INTO expense_entry(expense_no,expense_date,category,description,amount,payment_method,reference_no) VALUES(?,?,?,?,?,?,?) RETURNING id";
            case Q002 -> "SELECT account_code,account_name,account_type,is_system,created_at FROM chart_of_account ORDER BY account_type,account_code";
            case Q003 -> "INSERT INTO chart_of_account(account_code,account_name,account_type,is_system) VALUES(?,?,?,FALSE) ON CONFLICT(account_code) DO UPDATE SET account_name=EXCLUDED.account_name WHERE chart_of_account.is_system=FALSE";
            case Q004 -> "SELECT id,journal_no,journal_date,memo,total_debit,total_credit,created_at FROM journal_entry WHERE (CAST(? AS date) IS NULL OR journal_date>=CAST(? AS date)) AND (CAST(? AS date) IS NULL OR journal_date<=CAST(? AS date)) ORDER BY journal_date DESC,id DESC";
            case Q005 -> "INSERT INTO journal_entry(journal_no,journal_date,memo,total_debit,total_credit) VALUES(?,?,?,?,?) RETURNING id";
            case Q006 -> "INSERT INTO journal_line(journal_id,account_code,debit,credit) VALUES(?,?,?,?)";
            case Q007 -> "SELECT a.account_code,a.account_name,COALESCE(SUM(l.debit-l.credit),0) AS movement FROM chart_of_account a JOIN journal_line l ON l.account_code=a.account_code JOIN journal_entry j ON j.id=l.journal_id WHERE a.account_code IN ('CASH','BANK') AND j.journal_date BETWEEN ? AND ? GROUP BY a.account_code,a.account_name ORDER BY a.account_code";
            case Q008 -> "SELECT hsn_sac,description,gst_rate,active FROM gst_hsn_rate ORDER BY hsn_sac";
            case Q009 -> "INSERT INTO gst_hsn_rate(hsn_sac,description,gst_rate,active) VALUES(?,?,?,?) ON CONFLICT(hsn_sac) DO UPDATE SET description=EXCLUDED.description,gst_rate=EXCLUDED.gst_rate,active=EXCLUDED.active";
            case Q010 -> "SELECT COUNT(*) AS invoice_count,COALESCE(SUM(taxable_value),0) AS taxable_value,COALESCE(SUM(cgst),0) AS cgst,COALESCE(SUM(sgst),0) AS sgst,COALESCE(SUM(igst),0) AS igst,COALESCE(SUM(total_tax),0) AS total_tax,COALESCE(SUM(invoice_total),0) AS invoice_total FROM gst_tax_invoice WHERE created_at::date BETWEEN ? AND ?";
            case Q011 -> "SELECT invoice_no,taxable_value,cgst,sgst,igst,total_tax,invoice_total,created_at FROM gst_tax_invoice WHERE created_at::date BETWEEN ? AND ? ORDER BY created_at";
            case Q012 -> "SELECT note_no,note_type,invoice_no,note_date,reason,taxable_value,tax_amount,total_amount,status FROM gst_credit_debit_note ORDER BY note_date DESC,note_no DESC";
            case Q013 -> "SELECT COUNT(*) FROM gst_tax_invoice WHERE invoice_no=?";
            case Q014 -> "INSERT INTO gst_credit_debit_note(note_no,note_type,invoice_no,note_date,reason,taxable_value,tax_amount,total_amount,status) VALUES(?,?,?,?,?,?,?,?, 'DRAFT')";
            case Q015 -> "INSERT INTO chart_of_account(account_code,account_name,account_type,is_system) VALUES(?,?,?,TRUE) ON CONFLICT(account_code) DO NOTHING";
            case Q016 -> "SELECT COUNT(*) FROM chart_of_account WHERE account_code=?";
            case Q017 -> "INSERT INTO journal_entry(journal_no,journal_date,memo,total_debit,total_credit,source_reference) VALUES(?,?,?,?,?,?) RETURNING id";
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
