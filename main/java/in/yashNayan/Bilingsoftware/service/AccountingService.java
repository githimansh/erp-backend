package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.dto.request.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public interface AccountingService {
    List<Map<String,Object>> expenses(String from, String to);
    Map<String,Object> createExpense(ExpenseRequest req);
    List<Map<String,Object>> accounts();
    Map<String,Object> createAccount(AccountRequest req);
    List<Map<String,Object>> journals(String from, String to);
    Map<String,Object> createJournal(JournalRequest req);
    Map<String,Object> profitLoss(String from, String to);
    Map<String,Object> balanceSheet(String asOf);
    Map<String,Object> cashFlow(String from, String to);
    List<Map<String,Object>> hsnRates();
    Map<String,Object> saveHsnRate(HsnRequest req);
    Map<String,Object> gstSummary(String from, String to);
    List<Map<String,Object>> gstNotes();
    Map<String,Object> createGstNote(GstNoteRequest req);
}
