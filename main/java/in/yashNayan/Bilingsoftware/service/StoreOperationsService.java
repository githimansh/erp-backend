package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.dto.request.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public interface StoreOperationsService {
    Map<String,Object> overview();
    List<Map<String,Object>> stores();
    Map<String,Object> saveStore(RecordRequest req);
    List<Map<String,Object>> employees();
    Map<String,Object> saveEmployee(RecordRequest req);
    List<Map<String,Object>> branchInventory(String storeCode);
    Map<String,Object> adjustBranchInventory(BranchStockRequest req);
    List<Map<String,Object>> transfers();
    Map<String,Object> createTransfer(TransferRequest req);
    Map<String,Object> dispatchTransfer(long id);
    Map<String,Object> receiveTransfer(long id);
    List<Map<String,Object>> branchMovements(String storeCode);
    Map<String,Object> barcodeLookup(String code);
    Map<String,Object> createBarcodeLabel(RecordRequest req);
    Map<String,Object> loyaltyAccount(String customerKey);
    Map<String,Object> loyaltyEntry(LoyaltyRequest req);
}
