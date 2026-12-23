package in.yashNayan.Bilingsoftware.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * Repository-owned SQL operations for AuditAndBackup.
 * SQL statements are centralized here; service implementations contain only query keys.
 */
@Repository
@RequiredArgsConstructor
public class AuditAndBackupRepository {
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
          SELECT id,username,action_type,http_method,request_path,response_status,ip_address,created_at
          FROM erp_phase9_audit_event ORDER BY created_at DESC LIMIT ?
          """;
            case Q002 -> """
          SELECT id,backup_name,created_by,created_at,table_count,record_count,backup_size_bytes
          FROM erp_phase9_backup ORDER BY created_at DESC LIMIT 100
          """;
            case Q003 -> """
              INSERT INTO erp_phase9_backup(backup_name,created_by,snapshot_data,table_count,record_count,backup_size_bytes)
              VALUES(?,?,CAST(? AS jsonb),?,?,?)
              RETURNING id
              """;
            case Q004 -> "SELECT snapshot_data::text FROM erp_phase9_backup WHERE id=?";
            case Q005 -> "SELECT COUNT(*) FROM erp_phase8_notification WHERE is_read=FALSE";
            case Q006 -> "SELECT COUNT(*) FROM erp_phase9_audit_event";
            case Q007 -> """
          SELECT id,store_code,title,message,severity,is_read,created_at
          FROM erp_phase8_notification WHERE notification_type='LOW_STOCK'
          ORDER BY created_at DESC LIMIT ?
          """;
            case Q008 -> "UPDATE erp_phase8_notification SET is_read=TRUE,read_at=CURRENT_TIMESTAMP WHERE id=? AND notification_type='LOW_STOCK'";
            case Q009 -> """
              INSERT INTO erp_phase8_notification(notification_key,store_code,notification_type,title,message,severity)
              VALUES(?,?,'LOW_STOCK',?,?,?)
              ON CONFLICT(notification_key) DO NOTHING
              """;
            case Q010 -> """
          SELECT COUNT(*) FROM erp_user_role ur
          JOIN erp_role r ON r.role_code=ur.role_code AND r.active=TRUE
          JOIN erp_role_permission rp ON rp.role_code=r.role_code
          WHERE ur.username=? AND ur.active=TRUE AND rp.permission_code=?
          """;
            case Q011 -> "SELECT COUNT(*) FROM erp_user_role WHERE username=? AND role_code='ADMIN' AND active=TRUE";
            case Q012 -> "INSERT INTO erp_phase9_audit_event(username,action_type,entity_type,entity_reference,details) VALUES(?,?,?,?,?::jsonb)";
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
