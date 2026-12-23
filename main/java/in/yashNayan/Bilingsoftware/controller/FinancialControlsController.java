package in.yashNayan.Bilingsoftware.controller;

import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.service.FinancialControlsService;
import in.yashNayan.Bilingsoftware.dto.request.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/erp/phase6")
@RequiredArgsConstructor
public class FinancialControlsController {
    private final FinancialControlsService service;

    @GetMapping("/status")
    public Map<String,Object> status() {
        return service.status();
    }

    @PostMapping("/integrations/backfill")
    public Map<String,Object> backfill() {
        return service.backfill();
    }

    @GetMapping("/opening-balances")
    public List<Map<String,Object>> openingBalances() {
        return service.openingBalances();
    }

    @PostMapping("/opening-balances")
    public Map<String,Object> openingBalances(@RequestBody OpeningRequest req) {
        return service.openingBalances(req);
    }

    @GetMapping("/bank/statement")
    public Map<String,Object> bankStatement() {
        return service.bankStatement();
    }

    @PostMapping("/bank/statement/import")
    public Map<String,Object> importStatement(@RequestBody BankImportRequest req) {
        return service.importStatement(req);
    }

    @PostMapping("/bank/statement/{id}/match")
    public Map<String,Object> matchBankLine(@PathVariable long id,@RequestBody MatchRequest req) {
        return service.matchBankLine(id, req);
    }

    @GetMapping("/inventory/valuation")
    public Map<String,Object> inventoryValuation() {
        return service.inventoryValuation();
    }

    @GetMapping("/audit")
    public List<Map<String,Object>> audit(@RequestParam(required=false) String entityType) {
        return service.audit(entityType);
    }

    @GetMapping("/periods")
    public List<Map<String,Object>> periods() {
        return service.periods();
    }

    @PostMapping("/periods/close")
    public Map<String,Object> closePeriod(@RequestBody PeriodRequest req) {
        return service.closePeriod(req);
    }

}
