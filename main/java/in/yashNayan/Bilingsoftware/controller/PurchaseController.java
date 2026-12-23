package in.yashNayan.Bilingsoftware.controller;

import in.yashNayan.Bilingsoftware.dto.request.*;
import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.service.PurchaseService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/erp/purchase-workflow")
@RequiredArgsConstructor
public class PurchaseController {
    private final PurchaseService service;

    @GetMapping
    
    public List<Map<String,Object>> listPurchases() {
        return service.listPurchases();
    }

    @GetMapping("/suppliers")
    public List<Map<String,Object>> supplierBalances() {
        return service.supplierBalances();
    }

    @GetMapping("/ledger")
    public List<Map<String,Object>> supplierLedger(@RequestParam(required=false) String supplierId) {
        return service.supplierLedger(supplierId);
    }

    @PostMapping
    
    public Map<String,Object> createPurchase(@RequestBody PurchaseRequest request) {
        return service.createPurchase(request);
    }

    @PostMapping("/{id}/receive")
    public Map<String,Object> receivePurchase(@PathVariable long id) {
        return service.receivePurchase(id);
    }

    @PostMapping("/payments")
    public Map<String,Object> paySupplier(@RequestBody SupplierPaymentRequest request) {
        return service.paySupplier(request);
    }

    @GetMapping("/payments")
    public List<Map<String,Object>> payments() {
        return service.payments();
    }

}
