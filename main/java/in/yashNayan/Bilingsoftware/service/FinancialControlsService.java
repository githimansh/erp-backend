package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.dto.request.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public interface FinancialControlsService {
    Map<String,Object> status();
    Map<String,Object> backfill();
    List<Map<String,Object>> openingBalances();
    Map<String,Object> openingBalances(OpeningRequest req);
    Map<String,Object> bankStatement();
    Map<String,Object> importStatement(BankImportRequest req);
    Map<String,Object> matchBankLine(long id, MatchRequest req);
    Map<String,Object> inventoryValuation();
    List<Map<String,Object>> audit(String entityType);
    List<Map<String,Object>> periods();
    Map<String,Object> closePeriod(PeriodRequest req);
}
