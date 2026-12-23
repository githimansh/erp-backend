package in.yashNayan.Bilingsoftware.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * Repository-owned SQL operations for AccessControl.
 * SQL statements are centralized here; service implementations contain only query keys.
 */
@Repository
@RequiredArgsConstructor
public class AccessControlRepository {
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
        Q012;

        public String sql() {
            return switch (this) {
                case Q001 -> """
                INSERT INTO erp_role(role_code, role_name, description, active)
                VALUES (?, ?, ?, ?)
                ON CONFLICT(role_code) DO UPDATE
                SET role_name = EXCLUDED.role_name,
                    description = EXCLUDED.description,
                    active = EXCLUDED.active
                """;
                case Q002 -> "DELETE FROM erp_role_permission WHERE role_code = ?";
                case Q003 -> "SELECT COUNT(*) FROM erp_role WHERE role_code = ? AND active = TRUE";
                case Q004 -> """
                INSERT INTO erp_user_role(username, role_code, store_code, active)
                VALUES (?, ?, ?, ?)
                ON CONFLICT(username) DO UPDATE
                SET role_code = EXCLUDED.role_code,
                    store_code = EXCLUDED.store_code,
                    active = EXCLUDED.active,
                    assigned_at = CURRENT_TIMESTAMP
                """;
                case Q005 -> "SELECT permission_code FROM erp_permission ORDER BY permission_code";
                case Q006 -> """
                SELECT rp.permission_code
                FROM erp_user_role ur
                JOIN erp_role r
                    ON r.role_code = ur.role_code AND r.active = TRUE
                JOIN erp_role_permission rp
                    ON rp.role_code = r.role_code
                WHERE ur.username = ? AND ur.active = TRUE
                ORDER BY rp.permission_code
                """;
                case Q007 -> """
                    INSERT INTO erp_branch_pos_invoice(
                        invoice_no, store_code, cashier_username,
                        customer_name, customer_key, subtotal, discount,
                        tax_total, loyalty_redeemed, grand_total,
                        payment_method, items_payload
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb))
                    """;
                case Q008 -> """
                        INSERT INTO customer_ledger(
                            customer_id, customer_name, entry_type,
                            debit, credit, reference_no, payment_method, note
                        )
                        VALUES (?, ?, 'CREDIT_SALE', ?, 0, ?, 'CREDIT', 'Branch POS credit sale')
                        """;
                case Q009 -> """
                SELECT i.store_code,
                       COUNT(*) invoice_count,
                       COALESCE(SUM(i.subtotal-i.discount-i.loyalty_redeemed),0) net_sales,
                       COALESCE(SUM(i.tax_total),0) tax_total,
                       COALESCE(SUM(i.grand_total),0) gross_collected,
                       COALESCE(SUM(cost.cost_total),0) cost_total,
                       COALESCE(SUM(i.subtotal-i.discount-i.loyalty_redeemed-cost.cost_total),0) gross_profit
                FROM erp_branch_pos_invoice i
                LEFT JOIN LATERAL (
                    SELECT COALESCE(SUM((x->>'costTotal')::numeric),0) cost_total
                    FROM jsonb_array_elements(i.items_payload) x
                ) cost ON TRUE
                WHERE i.created_at::date BETWEEN ? AND ?
                  AND (CAST(? AS VARCHAR) IS NULL OR i.store_code = ?)
                GROUP BY i.store_code
                ORDER BY gross_profit DESC
                """;
                case Q010 -> """
                SELECT si.store_code, si.product_id, si.product_name, si.quantity,
                       COALESCE(NULLIF(p.payload->>'reorderLevel','')::numeric,5) reorder_level
                FROM erp_store_inventory si
                LEFT JOIN erp_record p
                    ON p.module_key = 'products' AND p.record_key = si.product_id
                WHERE si.quantity <= COALESCE(NULLIF(p.payload->>'reorderLevel','')::numeric,5)
                  AND (CAST(? AS VARCHAR) IS NULL OR si.store_code = ?)
                """;
                case Q011 -> """
                    INSERT INTO erp_phase8_notification(
                        notification_key, store_code, notification_type,
                        title, message, severity
                    )
                    VALUES (?, ?, 'LOW_STOCK',
                            'Low stock: ' || ?,
                            'Branch stock is ' || ? || '; reorder level is ' || ?,
                            'WARNING')
                    ON CONFLICT(notification_key) DO NOTHING
                    """;
                case Q012 -> """
                SELECT COUNT(*)
                FROM erp_user_role ur
                JOIN erp_role r
                    ON r.role_code = ur.role_code AND r.active = TRUE
                JOIN erp_role_permission rp
                    ON rp.role_code = r.role_code
                WHERE ur.username = ?
                  AND ur.active = TRUE
                  AND rp.permission_code = ?
                """;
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

    public <T> List<T> queryForList(Query query, Class<T> elementType, Object... args) {
        return jdbc.queryForList(query.sql(), elementType, args);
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
