package in.yashNayan.Bilingsoftware.service.impl;

import in.yashNayan.Bilingsoftware.dto.request.*;

import in.yashNayan.Bilingsoftware.service.AuditAndBackupService;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import in.yashNayan.Bilingsoftware.repository.AuditAndBackupRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AuditAndBackupServiceImpl implements AuditAndBackupService {
    private final AuditAndBackupRepository jdbc;
    private final ObjectMapper mapper;

    private static final List<String> SNAPSHOT_TABLES = List.of(
        "erp_record","pos_invoice","stock_ledger","purchase_order","supplier_ledger",
        "supplier_payment","sales_return","sales_return_item","customer_ledger",
        "gst_tax_invoice","chart_of_account","journal_entry","journal_line",
        "expense_entry","gst_hsn_rate","gst_credit_debit_note","accounting_period",
        "bank_statement_line","erp_store_inventory","erp_stock_transfer",
        "erp_stock_transfer_line","erp_phase7_stock_movement","erp_loyalty_ledger",
        "erp_role","erp_permission","erp_role_permission","erp_user_role",
        "erp_branch_pos_invoice","erp_phase8_notification","erp_barcode_label_job"
    );

    
    public List<Map<String,Object>> audit(int limit) {
        requireAdmin();
        int safeLimit=Math.max(1,Math.min(limit,500));
        return jdbc.query(AuditAndBackupRepository.Query.Q001,(rs,n)->{
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("id",rs.getLong("id"));m.put("username",rs.getString("username"));
            m.put("action",rs.getString("action_type"));m.put("method",rs.getString("http_method"));
            m.put("path",rs.getString("request_path"));m.put("status",rs.getInt("response_status"));
            m.put("ip",rs.getString("ip_address"));m.put("createdAt",rs.getTimestamp("created_at").toInstant().toString());
            return m;
          },safeLimit);
    }

    
    public List<Map<String,Object>> backups() {
        requireAdmin();
        return jdbc.query(AuditAndBackupRepository.Query.Q002,(rs,n)->{
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("id",rs.getLong("id"));m.put("backupName",rs.getString("backup_name"));
            m.put("createdBy",rs.getString("created_by"));m.put("createdAt",rs.getTimestamp("created_at").toInstant().toString());
            m.put("tableCount",rs.getInt("table_count"));m.put("recordCount",rs.getLong("record_count"));
            m.put("sizeBytes",rs.getLong("backup_size_bytes"));return m;
          });
    }

    
    @Transactional
    public Map<String,Object> createBackup(BackupRequest request) {
        requireAdmin();
        Map<String,Object> data=new LinkedHashMap<>();
        long recordCount=0;
        for(String table:SNAPSHOT_TABLES) {
            String json=jdbc.queryForObject("SELECT COALESCE(jsonb_agg(to_jsonb(t)),'[]'::jsonb)::text FROM "+table+" t",String.class);
            try {
                JsonNode rows=mapper.readTree(json);
                recordCount+=rows.size();
                data.put(table,rows);
            } catch(Exception ex) {
                throw new IllegalStateException("Could not snapshot table "+table,ex);
            }
        }
        String backupName=(request==null||blank(request.backupName))
                ?"retail-erp-"+LocalDate.now()+"-"+UUID.randomUUID().toString().substring(0,8)
                :request.backupName.trim();
        Map<String,Object> snapshot=new LinkedHashMap<>();
        snapshot.put("formatVersion",1);snapshot.put("application","Retail ERP");
        snapshot.put("createdAt",java.time.OffsetDateTime.now().toString());
        snapshot.put("createdBy",currentUser());snapshot.put("tables",data);
        try {
            String json=mapper.writeValueAsString(snapshot);
            Long id=jdbc.queryForObject(AuditAndBackupRepository.Query.Q003,Long.class,backupName,currentUser(),json,SNAPSHOT_TABLES.size(),recordCount,json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
            audit("BACKUP_CREATED","BACKUP",String.valueOf(id),Map.of("backupName",backupName,"recordCount",recordCount));
            return Map.of("success",true,"id",id,"backupName",backupName,"tableCount",SNAPSHOT_TABLES.size(),"recordCount",recordCount);
        } catch(Exception ex) {
            throw new IllegalStateException("Backup snapshot could not be saved",ex);
        }
    }

    
    public Map<String,Object> downloadBackup(long id) {
        requireAdmin();
        List<String> rows=jdbc.query(AuditAndBackupRepository.Query.Q004,
                (rs,n)->rs.getString(1),id);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Backup not found");
        try {
            @SuppressWarnings("unchecked")
            Map<String,Object> snapshot=mapper.readValue(rows.get(0),Map.class);
            audit("BACKUP_EXPORTED","BACKUP",String.valueOf(id),Map.of());
            return snapshot;
        } catch(Exception ex) { throw new IllegalStateException("Backup snapshot could not be read",ex); }
    }

    
    public Map<String,Object> previewRestore(long id) {
        requireAdmin();
        List<String> rows=jdbc.query(AuditAndBackupRepository.Query.Q004,
                (rs,n)->rs.getString(1),id);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Backup not found");
        try {
            JsonNode root=mapper.readTree(rows.get(0));
            JsonNode tables=root.path("tables");
            List<Map<String,Object>> summary=new ArrayList<>();
            tables.fields().forEachRemaining(e->summary.add(Map.of("table",e.getKey(),"records",e.getValue().size())));
            audit("BACKUP_RESTORE_PREVIEWED","BACKUP",String.valueOf(id),Map.of("tables",summary.size()));
            return Map.of("safeMode",true,"restoreExecuted",false,"message","Preview only. No live records were changed. Take an external PostgreSQL backup and perform a reviewed restore procedure before replacing production data.","tables",summary);
        } catch(Exception ex) { throw new IllegalStateException("Backup validation failed",ex); }
    }

    
    public Map<String,Object> health() {
        requirePermission("DASHBOARD_VIEW");
        Integer pending=jdbc.queryForObject(AuditAndBackupRepository.Query.Q005,Integer.class);
        Long auditCount=jdbc.queryForObject(AuditAndBackupRepository.Query.Q006,Long.class);
        return Map.of("status","AVAILABLE","unreadNotifications",pending==null?0:pending,
                "auditEvents",auditCount==null?0:auditCount,"serverDate",LocalDate.now().toString());
    }

    
    public Map<String,Object> runStockAlerts() {
        requirePermission("ALERTS_MANAGE");
        int created=generateStockAlerts();
        audit("STOCK_ALERT_SCAN","INVENTORY","MANUAL",Map.of("created",created));
        return Map.of("success",true,"created",created,"message","Stock alert scan completed");
    }

    
    public List<Map<String,Object>> stockAlerts(int limit) {
        requirePermission("ALERTS_MANAGE");
        int safeLimit=Math.max(1,Math.min(limit,300));
        return jdbc.query(AuditAndBackupRepository.Query.Q007,(rs,n)->{
            Map<String,Object> m=new LinkedHashMap<>();m.put("id",rs.getLong("id"));
            m.put("storeCode",rs.getString("store_code"));m.put("title",rs.getString("title"));
            m.put("message",rs.getString("message"));m.put("severity",rs.getString("severity"));
            m.put("read",rs.getBoolean("is_read"));m.put("createdAt",rs.getTimestamp("created_at").toInstant().toString());return m;
          },safeLimit);
    }

    
    public Map<String,Object> markAlertRead(long id) {
        requirePermission("ALERTS_MANAGE");
        int changed=jdbc.update(AuditAndBackupRepository.Query.Q008,id);
        if(changed==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Stock alert not found");
        audit("STOCK_ALERT_READ","NOTIFICATION",String.valueOf(id),Map.of());
        return Map.of("success",true,"id",id);
    }

    @Transactional
    public int generateStockAlerts() {
        String sql="""
          SELECT i.store_code,i.product_id,i.product_name,i.quantity,
                 CASE WHEN COALESCE(p.payload->>'reorderLevel','') ~ '^[0-9]+(\\.[0-9]+)?$'
                      THEN (p.payload->>'reorderLevel')::numeric ELSE 0 END AS reorder_level
          FROM erp_store_inventory i
          LEFT JOIN erp_record p ON p.module_key='products' AND p.record_key=i.product_id
          WHERE i.quantity <= CASE WHEN COALESCE(p.payload->>'reorderLevel','') ~ '^[0-9]+(\\.[0-9]+)?$'
                                   THEN (p.payload->>'reorderLevel')::numeric ELSE 0 END
            AND i.quantity >= 0
          """;
        List<Map<String,Object>> low=jdbc.queryForList(sql);
        int created=0;
        for(Map<String,Object> row:low) {
            String store=Objects.toString(row.get("store_code"),"");
            String product=Objects.toString(row.get("product_id"),"");
            String key="P9-LOW-STOCK-"+store+"-"+product+"-"+LocalDate.now();
            String name=Objects.toString(row.get("product_name"),product);
            int n=jdbc.update(AuditAndBackupRepository.Query.Q009,key,store,"Low stock: "+name,"Available "+row.get("quantity")+"; reorder level "+row.get("reorder_level"),"WARNING");
            created+=n;
        }
        return created;
    }

    private void requirePermission(String permission) {
        Authentication auth=SecurityContextHolder.getContext().getAuthentication();
        if(auth==null||!auth.isAuthenticated()||"anonymousUser".equals(auth.getName()))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Authentication required");
        if(auth.getAuthorities().stream().anyMatch(a->"ROLE_ADMIN".equals(a.getAuthority()))) return;
        Integer n=jdbc.queryForObject(AuditAndBackupRepository.Query.Q010,Integer.class,auth.getName(),permission);
        if(n==null||n==0) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Missing permission: "+permission);
    }
    private void requireAdmin() {
        Authentication auth=SecurityContextHolder.getContext().getAuthentication();
        if(auth==null||!auth.isAuthenticated()||"anonymousUser".equals(auth.getName()))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Authentication required");
        if(auth.getAuthorities().stream().anyMatch(a->"ROLE_ADMIN".equals(a.getAuthority()))) return;
        Integer n=jdbc.queryForObject(AuditAndBackupRepository.Query.Q011,Integer.class,auth.getName());
        if(n==null||n==0) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Platform administrator access required");
    }
    private String currentUser() {
        Authentication a=SecurityContextHolder.getContext().getAuthentication();
        return a==null?"system":a.getName();
    }
    private void audit(String action,String entity,String ref,Map<String,?> details) {
        try { jdbc.update(AuditAndBackupRepository.Query.Q012,
                currentUser(),action,entity,ref,mapper.writeValueAsString(details)); }
        catch(Exception ex) { throw new IllegalStateException("Audit event could not be saved",ex); }
    }
    private static boolean blank(String s){return s==null||s.isBlank();}
    
}
