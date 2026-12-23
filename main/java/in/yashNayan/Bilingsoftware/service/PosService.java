package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.dto.request.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public interface PosService {
    List<Map<String, Object>> invoices();
    List<Map<String,Object>> stockLedger();
    Map<String,Object> checkout(CheckoutRequest request);
    Map<String,Object> adjustStock(StockAdjustment request);
}
