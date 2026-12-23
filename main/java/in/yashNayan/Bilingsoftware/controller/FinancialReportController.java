package in.yashNayan.Bilingsoftware.controller;

import in.yashNayan.Bilingsoftware.dto.response.FinancialReport;
import in.yashNayan.Bilingsoftware.service.FinancialReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/erp/reports")
public class FinancialReportController {
    private final FinancialReportService reports;

    @GetMapping("/financial")
    public FinancialReport financial(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        return reports.generate(from,to);
    }
}
