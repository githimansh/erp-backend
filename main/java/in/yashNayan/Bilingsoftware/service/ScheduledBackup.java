package in.yashNayan.Bilingsoftware.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Optional scheduled pg_dump. Disabled unless explicitly enabled by configuration. */
@Component
@ConditionalOnProperty(name="erp.backup.schedule.enabled", havingValue="true")
public class ScheduledBackup {
    private final BackupService backups;
    public ScheduledBackup(BackupService backups){this.backups=backups;}

    @Scheduled(cron="${erp.backup.schedule.cron:0 0 2 * * *}", zone="Asia/Kolkata")
    public void runNightlyBackup(){
        backups.createBackup(null,"system-scheduled");
    }
}
