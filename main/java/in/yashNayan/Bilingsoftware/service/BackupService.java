package in.yashNayan.Bilingsoftware.service;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public interface BackupService {
    Map<String, Object> readiness();
    List<Map<String, Object>> securityChecklist();
    Map<String, Object> createBackup(String requestedName, String createdBy);
    List<Map<String, Object>> listBackups();
    Path backupFile(long id);
    Map<String, Object> verify(long id);
    Map<String, Object> restoreDryRun(long id);
    Map<String, Object> retentionPreview(int keepDays);
}
