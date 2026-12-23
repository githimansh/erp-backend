package in.yashNayan.Bilingsoftware.controller;

import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.service.AccountingService;
import in.yashNayan.Bilingsoftware.dto.request.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/erp/phase5")
@RequiredArgsConstructor
public class AccountingController {
    private final AccountingService service;

    @GetMapping("/expenses")
    public List<Map<String,Object>> expenses(@RequestParam(required=false) String from,
                                             @RequestParam(required=false) String to) {
        return service.expenses(from, to);
    }

    @PostMapping("/expenses")
    public Map<String,Object> createExpense(@RequestBody ExpenseRequest req) {
        return service.createExpense(req);
    }

    @GetMapping("/accounts")
    public List<Map<String,Object>> accounts() {
        return service.accounts();
    }

    @PostMapping("/accounts")
    public Map<String,Object> createAccount(@RequestBody AccountRequest req) {
        return service.createAccount(req);
    }

    @GetMapping("/journals")
    public List<Map<String,Object>> journals(@RequestParam(required=false) String from,@RequestParam(required=false) String to) {
        return service.journals(from, to);
    }

    @PostMapping("/journals")
    public Map<String,Object> createJournal(@RequestBody JournalRequest req) {
        return service.createJournal(req);
    }

    @GetMapping("/reports/profit-loss")
    public Map<String,Object> profitLoss(@RequestParam(required=false) String from,@RequestParam(required=false) String to) {
        return service.profitLoss(from, to);
    }

    @GetMapping("/reports/balance-sheet")
    public Map<String,Object> balanceSheet(@RequestParam(required=false) String asOf) {
        return service.balanceSheet(asOf);
    }

    @GetMapping("/reports/cash-flow")
    public Map<String,Object> cashFlow(@RequestParam(required=false) String from,@RequestParam(required=false) String to) {
        return service.cashFlow(from, to);
    }

    @GetMapping("/gst/hsn-rates")
    public List<Map<String,Object>> hsnRates() {
        return service.hsnRates();
    }

    @PostMapping("/gst/hsn-rates")
    public Map<String,Object> saveHsnRate(@RequestBody HsnRequest req) {
        return service.saveHsnRate(req);
    }

    @GetMapping("/gst/summary")
    public Map<String,Object> gstSummary(@RequestParam String from,@RequestParam String to) {
        return service.gstSummary(from, to);
    }

    @GetMapping("/gst/notes")
    public List<Map<String,Object>> gstNotes() {
        return service.gstNotes();
    }

    @PostMapping("/gst/notes")
    public Map<String,Object> createGstNote(@RequestBody GstNoteRequest req) {
        return service.createGstNote(req);
    }

}
