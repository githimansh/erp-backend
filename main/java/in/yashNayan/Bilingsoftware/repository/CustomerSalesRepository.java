package in.yashNayan.Bilingsoftware.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * Repository-owned SQL operations for CustomerSales.
 * SQL statements are centralized here; service implementations contain only query keys.
 */
@Repository
@RequiredArgsConstructor
public class CustomerSalesRepository {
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
        Q020;

        public String sql() {
            return switch (this) {
            case Q001 -> "SELECT return_no,invoice_no,customer_name,reason,refund_method,refund_amount,due_applied,status,items_payload::text,created_at FROM sales_return ORDER BY created_at DESC";
            case Q002 -> "SELECT customer_name,items_payload::text FROM pos_invoice WHERE invoice_no=? FOR UPDATE";
            case Q003 -> "SELECT COALESCE(SUM(quantity),0) FROM sales_return_item WHERE invoice_no=? AND product_id=?";
            case Q004 -> "SELECT payload::text FROM erp_record WHERE module_key='products' AND record_key=? FOR UPDATE";
            case Q005 -> "UPDATE erp_record SET payload=CAST(? AS jsonb),updated_at=CURRENT_TIMESTAMP WHERE module_key='products' AND record_key=?";
            case Q006 -> "INSERT INTO stock_ledger(product_id,product_name,movement_type,quantity,reference_no,note) VALUES(?,?,?,?,?,?)";
            case Q007 -> "INSERT INTO sales_return(return_no,invoice_no,customer_name,reason,refund_method,refund_amount,due_applied,items_payload) VALUES(?,?,?,?,?,?,?,CAST(? AS jsonb))";
            case Q008 -> "INSERT INTO sales_return_item(return_no,invoice_no,product_id,product_name,quantity,refund_amount) VALUES(?,?,?,?,?,?)";
            case Q009 -> "INSERT INTO customer_ledger(customer_id,customer_name,entry_type,debit,credit,reference_no,payment_method,note) VALUES(?,?, 'SALES_RETURN_CREDIT',0,?,?,?,?)";
            case Q010 -> "SELECT entry_type,debit,credit,reference_no,payment_method,note,created_at FROM customer_ledger WHERE customer_id=? ORDER BY created_at DESC";
            case Q011 -> "SELECT COUNT(*) FROM pos_invoice WHERE invoice_no=?";
            case Q012 -> "INSERT INTO customer_ledger(customer_id,customer_name,entry_type,debit,credit,reference_no,note) VALUES(?,?,'CREDIT_SALE',?,0,?,?) RETURNING id";
            case Q013 -> "SELECT payment_method FROM pos_invoice WHERE invoice_no=?";
            case Q014 -> "SELECT COUNT(*) FROM journal_entry WHERE source_reference=?";
            case Q015 -> "INSERT INTO customer_ledger(customer_id,customer_name,entry_type,debit,credit,reference_no,payment_method,note) VALUES(?,?,'PAYMENT',0,?,?,?,?) RETURNING id";
            case Q016 -> "SELECT invoice_no,seller_gstin,buyer_gstin,place_of_supply,supply_type,taxable_value,cgst,sgst,igst,total_tax,invoice_total,created_at FROM gst_tax_invoice ORDER BY created_at DESC";
            case Q017 -> "SELECT items_payload::text,subtotal,discount,grand_total FROM pos_invoice WHERE invoice_no=?";
            case Q018 -> "INSERT INTO gst_tax_invoice(invoice_no,seller_gstin,buyer_gstin,place_of_supply,supply_type,taxable_value,cgst,sgst,igst,total_tax,invoice_total,payload) VALUES(?,?,?,?,?,?,?,?,?,?,?,CAST(? AS jsonb)) ON CONFLICT(invoice_no) DO UPDATE SET seller_gstin=EXCLUDED.seller_gstin,buyer_gstin=EXCLUDED.buyer_gstin,place_of_supply=EXCLUDED.place_of_supply,supply_type=EXCLUDED.supply_type,taxable_value=EXCLUDED.taxable_value,cgst=EXCLUDED.cgst,sgst=EXCLUDED.sgst,igst=EXCLUDED.igst,total_tax=EXCLUDED.total_tax,invoice_total=EXCLUDED.invoice_total,payload=EXCLUDED.payload";
            case Q019 -> "SELECT payload::text FROM erp_record WHERE module_key='customers' AND record_key=?";
            case Q020 -> "SELECT COALESCE(SUM(debit-credit),0) FROM customer_ledger WHERE customer_id=?";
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
