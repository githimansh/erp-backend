package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.dto.request.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public interface PurchaseService {
    List<Map<String,Object>> listPurchases();
    List<Map<String,Object>> supplierBalances();
    List<Map<String,Object>> supplierLedger(String supplierId);
    Map<String,Object> createPurchase(PurchaseRequest request);
    Map<String,Object> receivePurchase(long id);
    Map<String,Object> paySupplier(SupplierPaymentRequest request);
    List<Map<String,Object>> payments();
}
