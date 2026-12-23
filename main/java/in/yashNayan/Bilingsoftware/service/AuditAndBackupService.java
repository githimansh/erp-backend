package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.dto.request.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

public interface AuditAndBackupService {
    int generateStockAlerts();
    List<Map<String,Object>> audit(int limit);
    List<Map<String,Object>> backups();
    Map<String,Object> createBackup(BackupRequest request);
    Map<String,Object> downloadBackup(long id);
    Map<String,Object> previewRestore(long id);
    Map<String,Object> health();
    Map<String,Object> runStockAlerts();
    List<Map<String,Object>> stockAlerts(int limit);
    Map<String,Object> markAlertRead(long id);
}
