package in.yashNayan.Bilingsoftware.service.impl;

import in.yashNayan.Bilingsoftware.service.BackupService;
import in.yashNayan.Bilingsoftware.entity.BackupJobEntity;
import in.yashNayan.Bilingsoftware.repository.BackupJobRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Phase 10 native PostgreSQL backup service.
 * Uses pg_dump/pg_restore directly (never a shell), keeps credentials in the
 * child process environment, and never executes a restore operation.
 */
@Service
@RequiredArgsConstructor
public class BackupServiceImpl implements BackupService {
    private final BackupJobRepository backupJobRepository;

    @Value("${spring.datasource.url}") private String jdbcUrl;
    @Value("${spring.datasource.username}") private String dbUsername;
    @Value("${spring.datasource.password}") private String dbPassword;
    @Value("${erp.backup.directory:./retail-erp-backups}") private String backupDirectory;
    @Value("${erp.backup.pg-dump:pg_dump}") private String pgDump;
    @Value("${erp.backup.pg-restore:pg_restore}") private String pgRestore;
    @Value("${erp.backup.timeout-seconds:900}") private long timeoutSeconds;

    private static final Pattern JDBC = Pattern.compile(
        "^jdbc:postgresql://([^/:?]+)(?::(\\d+))?/([^?]+)(?:\\?.*)?$"
    );


    @Override
    public Map<String,Object> readiness() {
        long backupCount = backupJobRepository.count();
        Integer databaseCheck = 1;
        return Map.of("database", "UP", "databaseCheck", databaseCheck,
                "backupJobs", backupCount,
                "nativeBackup", "Requires pg_dump and pg_restore on the application host",
                "restoreMode", "VALIDATE_ONLY", "apiPolicy", "GET_POST_ONLY");
    }

    @Override
    public List<Map<String,Object>> securityChecklist() {
        return List.of(
            checklist("JWT secret is externally configured", "Set JWT_SECRET to a long random secret; do not use the development default."),
            checklist("PostgreSQL credentials are externally configured", "Set DB_USERNAME and DB_PASSWORD using a secret manager."),
            checklist("HTTPS is enabled at the reverse proxy", "Terminate TLS and forward only trusted proxy headers."),
            checklist("Legacy APIs have endpoint-level permission checks", "Review every controller; phase-level checks do not automatically cover all legacy endpoints."),
            checklist("Backup files are stored off-host", "Copy verified .dump files to encrypted off-site/object storage."),
            checklist("Restore drill has been completed", "Perform a restore to a separate staging database and validate business totals."),
            checklist("Database least-privilege account is configured", "Use a dedicated application DB role; reserve backup/restore privileges for an operator.")
        );
    }

    private Map<String,Object> checklist(String item, String guidance) {
        return Map.of("item", item, "guidance", guidance, "complete", false, "status", "REVIEW_REQUIRED");
    }

    @Override
    public Map<String,Object> createBackup(String requestedName, String createdBy) {
        DbTarget db = parseTarget();
        Path directory = Paths.get(backupDirectory).toAbsolutePath().normalize();
        try {
            Files.createDirectories(directory);
            String safe = (requestedName == null || requestedName.isBlank())
                ? "retail-erp-" + OffsetDateTime.now().toString().replace(':','-')
                : requestedName.trim().replaceAll("[^A-Za-z0-9._-]", "-");
            if (safe.length() > 90) safe = safe.substring(0,90);
            Path output = directory.resolve(safe + ".dump").normalize();
            if (!output.getParent().equals(directory)) throw new IllegalArgumentException("Invalid backup name");
            if (Files.exists(output)) output = directory.resolve(safe + "-" + UUID.randomUUID().toString().substring(0,8) + ".dump");

            List<String> command = new ArrayList<>(List.of(pgDump, "--format=custom", "--no-owner",
                "--no-privileges", "--host=" + db.host, "--port=" + db.port,
                "--username=" + dbUsername, "--dbname=" + db.database, "--file=" + output));
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            pb.redirectOutput(directory.resolve(output.getFileName()+".log").toFile());
            pb.environment().put("PGPASSWORD", dbPassword);
            pb.environment().put("PGCONNECT_TIMEOUT", "15");
            Process process = pb.start();
            boolean finished = process.waitFor(Math.max(30,timeoutSeconds), TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                Files.deleteIfExists(output);
                throw new IllegalStateException("pg_dump timed out; check backup logs and database connectivity");
            }
            if (process.exitValue()!=0 || !Files.exists(output) || Files.size(output)==0) {
                Files.deleteIfExists(output);
                throw new IllegalStateException("pg_dump failed. Check the backup log and PostgreSQL client installation.");
            }
            String checksum = sha256(output);
            long size = Files.size(output);
            OffsetDateTime completedAt = OffsetDateTime.now();
            BackupJobEntity savedJob = backupJobRepository.save(BackupJobEntity.builder()
                    .backupName(output.getFileName().toString())
                    .filePath(output.toString())
                    .createdBy(createdBy)
                    .status("COMPLETED")
                    .fileSizeBytes(size)
                    .sha256Checksum(checksum)
                    .startedAt(completedAt)
                    .completedAt(completedAt)
                    .createdAt(completedAt)
                    .build());
            Long id = savedJob.getId();
            return Map.of("id",id,"backupName",output.getFileName().toString(),"status","COMPLETED",
                "sizeBytes",size,"sha256",checksum,"createdAt",OffsetDateTime.now().toString());
        } catch (IOException e) {
            throw new IllegalStateException("Could not run pg_dump. Install PostgreSQL client tools and configure erp.backup.pg-dump.",e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Backup interrupted",e);
        }
    }

    @Override
    public List<Map<String,Object>> listBackups() {
        return backupJobRepository.findTop200ByOrderByIdDesc().stream()
                .map(job -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", job.getId());
                    row.put("backupName", job.getBackupName());
                    row.put("status", job.getStatus());
                    row.put("fileSizeBytes", job.getFileSizeBytes());
                    row.put("sha256Checksum", job.getSha256Checksum());
                    row.put("createdBy", job.getCreatedBy());
                    row.put("startedAt", job.getStartedAt());
                    row.put("completedAt", job.getCompletedAt());
                    return row;
                }).toList();
    }

    @Override
    public Path backupFile(long id) {
        BackupJobEntity job = backupJobRepository.findByIdAndStatus(id, "COMPLETED")
                .orElseThrow(() -> new IllegalArgumentException("Completed backup not found: " + id));
        String storedPath = job.getFilePath();
        Path file=Paths.get(Objects.toString(storedPath)).toAbsolutePath().normalize();
        Path allowed=Paths.get(backupDirectory).toAbsolutePath().normalize();
        if(!file.startsWith(allowed) || !Files.isRegularFile(file))
            throw new IllegalStateException("Backup file is unavailable or outside the configured backup directory");
        return file;
    }

    @Override
    public Map<String,Object> verify(long id) {
        BackupJobEntity backup = backupJobRepository.findByIdAndStatus(id, "COMPLETED")
                .orElseThrow(() -> new IllegalArgumentException("Completed backup not found: " + id));
        Map<String,Object> row = new LinkedHashMap<>();
        row.put("file_path", backup.getFilePath());
        row.put("sha256_checksum", backup.getSha256Checksum());
        Path file=Paths.get(Objects.toString(row.get("file_path"))).toAbsolutePath().normalize();
        Path allowed=Paths.get(backupDirectory).toAbsolutePath().normalize();
        if(!file.startsWith(allowed)) throw new IllegalStateException("Backup path is outside the configured backup directory");
        if(!Files.isRegularFile(file)) return Map.of("valid",false,"message","Backup file is missing");
        try {
            String actual=sha256(file);
            boolean checksum=actual.equalsIgnoreCase(Objects.toString(row.get("sha256_checksum"),""));
            if(!checksum) return Map.of("valid",false,"checksumValid",false,"message","SHA-256 checksum mismatch");
            List<String> command=List.of(pgRestore,"--list",file.toString());
            ProcessBuilder pb=new ProcessBuilder(command).redirectErrorStream(true);
            Path log=allowed.resolve("verify-"+id+".log");
            pb.redirectOutput(log.toFile());
            Process process=pb.start();
            boolean done=process.waitFor(Math.max(30,timeoutSeconds),TimeUnit.SECONDS);
            if(!done){process.destroyForcibly();return Map.of("valid",false,"checksumValid",true,"message","pg_restore verification timed out");}
            boolean readable=process.exitValue()==0;
            return Map.of("valid",readable,"checksumValid",true,"message",readable?
                "Archive checksum and PostgreSQL TOC verification passed":"pg_restore could not read this archive; inspect verification log");
        } catch(IOException e) {
            throw new IllegalStateException("Could not run pg_restore. Install PostgreSQL client tools.",e);
        } catch(InterruptedException e) {
            Thread.currentThread().interrupt();throw new IllegalStateException("Verification interrupted",e);
        }
    }

    @Override
    public Map<String,Object> restoreDryRun(long id) {
        Map<String,Object> result=verify(id);
        Map<String,Object> response=new LinkedHashMap<>(result);
        response.put("restoreExecuted",false);
        response.put("warning","This is a non-destructive archive validation only. No database objects or rows were changed.");
        response.put("nextStep","For an actual restore, use a maintenance window and an independently reviewed pg_restore runbook against a separate target database.");
        return response;
    }

    @Override
    public Map<String,Object> retentionPreview(int keepDays) {
        int days=Math.max(1,Math.min(keepDays,3650));
        Long old=backupJobRepository.countByCreatedAtBefore(OffsetDateTime.now().minusDays(days));
        return Map.of("keepDays",days,"olderBackupCount",old==null?0:old,
            "deletionPerformed",false,"message","Preview only. No backup files or metadata were deleted.");
    }

    private DbTarget parseTarget() {
        Matcher m=JDBC.matcher(jdbcUrl);
        if(!m.matches()) throw new IllegalStateException("Phase 10 backup supports jdbc:postgresql://host:port/database URLs");
        return new DbTarget(m.group(1),m.group(2)==null?"5432":m.group(2),m.group(3).split("\\?")[0]);
    }
    private String sha256(Path path) throws IOException {
        final MessageDigest digest;
        try { digest=MessageDigest.getInstance("SHA-256"); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IOException("SHA-256 is unavailable",e); }
        try(var in=Files.newInputStream(path)){byte[] b=new byte[8192];int n;while((n=in.read(b))>0)digest.update(b,0,n);}
        return HexFormat.of().formatHex(digest.digest());
    }
    private record DbTarget(String host,String port,String database) {}
}
