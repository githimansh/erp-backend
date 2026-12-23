package in.yashNayan.Bilingsoftware.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * Repository-owned SQL operations for StoreOperations.
 * SQL statements are centralized here; service implementations contain only query keys.
 */
@Repository
@RequiredArgsConstructor
public class StoreOperationsRepository {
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
            case Q001 -> """
            SELECT d::date AS sale_date, COALESCE(SUM(p.grand_total),0) AS sales
            FROM generate_series(CURRENT_DATE-6,CURRENT_DATE,interval '1 day') d
            LEFT JOIN pos_invoice p ON p.created_at::date=d::date
            GROUP BY d ORDER BY d
            """;
            case Q002 -> """
            SELECT x->>'productName' AS product_name,
                   COALESCE(SUM((x->>'quantity')::numeric),0) AS quantity,
                   COALESCE(SUM((x->>'lineTotal')::numeric),0) AS revenue
            FROM pos_invoice i CROSS JOIN LATERAL jsonb_array_elements(i.items_payload) x
            WHERE i.created_at >= CURRENT_DATE-30
            GROUP BY x->>'productName' ORDER BY revenue DESC LIMIT 5
            """;
            case Q003 -> """
            SELECT record_key AS product_id, payload->>'name' AS product_name,
                   COALESCE(NULLIF(payload->>'stock','')::numeric,0) AS stock,
                   COALESCE(NULLIF(payload->>'reorderLevel','')::numeric,5) AS reorder_level
            FROM erp_record WHERE module_key='products'
              AND COALESCE(NULLIF(payload->>'stock','')::numeric,0)
                  <= COALESCE(NULLIF(payload->>'reorderLevel','')::numeric,5)
            ORDER BY product_name LIMIT 20
            """;
            case Q004 -> """
            SELECT store_code,product_id,product_name,quantity,updated_at
            FROM erp_store_inventory ORDER BY store_code,product_name
            """;
            case Q005 -> """
            SELECT store_code,product_id,product_name,quantity,updated_at
            FROM erp_store_inventory WHERE store_code=? ORDER BY product_name
            """;
            case Q006 -> """
            INSERT INTO erp_store_inventory(store_code,product_id,product_name,quantity)
            VALUES(?,?,?,?) ON CONFLICT(store_code,product_id)
            DO UPDATE SET product_name=EXCLUDED.product_name,quantity=EXCLUDED.quantity,updated_at=CURRENT_TIMESTAMP
            """;
            case Q007 -> """
            INSERT INTO erp_phase7_stock_movement(store_code,product_id,product_name,movement_type,quantity,reference_no,note)
            VALUES(?,?,?,?,?,?,?)
            """;
            case Q008 -> "SELECT id,transfer_no,source_store,destination_store,status,note,created_at,dispatched_at,received_at FROM erp_stock_transfer ORDER BY created_at DESC";
            case Q009 -> "INSERT INTO erp_stock_transfer(transfer_no,source_store,destination_store,status,note) VALUES(?,?,?,'DRAFT',?) RETURNING id";
            case Q010 -> "INSERT INTO erp_stock_transfer_line(transfer_id,product_id,product_name,quantity) VALUES(?,?,?,?)";
            case Q011 -> "UPDATE erp_store_inventory SET quantity=quantity-?,updated_at=CURRENT_TIMESTAMP WHERE store_code=? AND product_id=?";
            case Q012 -> "INSERT INTO erp_phase7_stock_movement(store_code,product_id,product_name,movement_type,quantity,reference_no,note) VALUES(?,?,?,?,?,?,?)";
            case Q013 -> "UPDATE erp_stock_transfer SET status='IN_TRANSIT',dispatched_at=CURRENT_TIMESTAMP WHERE id=?";
            case Q014 -> """
                INSERT INTO erp_store_inventory(store_code,product_id,product_name,quantity) VALUES(?,?,?,?)
                ON CONFLICT(store_code,product_id) DO UPDATE SET quantity=erp_store_inventory.quantity+EXCLUDED.quantity,
                product_name=EXCLUDED.product_name,updated_at=CURRENT_TIMESTAMP
                """;
            case Q015 -> "UPDATE erp_stock_transfer SET status='RECEIVED',received_at=CURRENT_TIMESTAMP WHERE id=?";
            case Q016 -> """
            SELECT record_key,payload::text FROM erp_record WHERE module_key='products'
              AND (payload->>'barcode'=? OR payload->>'sku'=? OR record_key=?)
            LIMIT 1
            """;
            case Q017 -> """
            SELECT COALESCE(SUM(points),0) AS balance,COUNT(*) AS entries
            FROM erp_loyalty_ledger WHERE customer_key=?
            """;
            case Q018 -> """
            SELECT id,entry_type,points,reference_no,note,created_at FROM erp_loyalty_ledger
            WHERE customer_key=? ORDER BY created_at DESC LIMIT 100
            """;
            case Q019 -> "SELECT pg_advisory_xact_lock(hashtext(?))";
            case Q020 -> "SELECT COALESCE(SUM(points),0) FROM erp_loyalty_ledger WHERE customer_key=?";
            case Q021 -> """
            INSERT INTO erp_loyalty_ledger(customer_key,customer_name,entry_type,points,reference_no,note)
            VALUES(?,?,?,?,?,?) RETURNING id
            """;
            case Q022 -> "SELECT record_key,payload::text FROM erp_record WHERE module_key=? ORDER BY updated_at DESC";
            case Q023 -> """
                INSERT INTO erp_record(id,module_key,record_key,payload) VALUES(?,?,?,CAST(? AS jsonb))
                ON CONFLICT(module_key,record_key) DO UPDATE SET payload=EXCLUDED.payload,updated_at=CURRENT_TIMESTAMP
                """;
            case Q024 -> "SELECT payload::text FROM erp_record WHERE module_key='products' AND record_key=?";
            case Q025 -> "SELECT COUNT(*) FROM erp_record WHERE module_key='stores' AND upper(payload->>'code')=?";
            case Q026 -> "SELECT product_id,product_name,quantity FROM erp_stock_transfer_line WHERE transfer_id=? ORDER BY id";
            case Q027 -> "INSERT INTO erp_phase7_audit(action_type,entity_type,entity_reference,details) VALUES(?,?,?,CAST(? AS jsonb))";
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
