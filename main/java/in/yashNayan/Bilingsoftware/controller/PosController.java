package in.yashNayan.Bilingsoftware.controller;

import in.yashNayan.Bilingsoftware.dto.request.*;
import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.service.PosService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/erp/pos")
@RequiredArgsConstructor
public class PosController {
    private final PosService service;

    @GetMapping("/invoices")
    public List<Map<String, Object>> invoices() {
        return service.invoices();
    }

    @GetMapping("/stock-ledger")
    public List<Map<String,Object>> stockLedger() {
        return service.stockLedger();
    }

    @PostMapping("/checkout")
    public Map<String,Object> checkout(@RequestBody CheckoutRequest request) {
        return service.checkout(request);
    }

    @PostMapping("/stock-adjustment")
    public Map<String,Object> adjustStock(@RequestBody StockAdjustment request) {
        return service.adjustStock(request);
    }

}
