package in.yashNayan.Bilingsoftware.audit;

import in.yashNayan.Bilingsoftware.service.AuditAndBackupService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StockAlertScheduler {
    private final AuditAndBackupService auditAndBackupService;

    // Runs every day at 08:00 Asia/Kolkata. Override with erp.alerts.stock-cron if required.
    @Scheduled(cron="${erp.alerts.stock-cron:0 0 8 * * *}",zone="Asia/Kolkata")
    public void createDailyStockAlerts() {
        auditAndBackupService.generateStockAlerts();
    }
}
