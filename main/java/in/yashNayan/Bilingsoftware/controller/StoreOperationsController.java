package in.yashNayan.Bilingsoftware.controller;

import in.yashNayan.Bilingsoftware.service.StoreOperationsService;
import in.yashNayan.Bilingsoftware.dto.request.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/erp/phase7")
@RequiredArgsConstructor
public class StoreOperationsController {
    private final StoreOperationsService service;

    @GetMapping("/overview")
    public Map<String,Object> overview() {
        return service.overview();
    }

    @GetMapping("/stores")
    public List<Map<String,Object>> stores() {
        return service.stores();
    }

    @PostMapping("/stores")
    public Map<String,Object> saveStore(@RequestBody RecordRequest req) {
        return service.saveStore(req);
    }

    @GetMapping("/employees")
    public List<Map<String,Object>> employees() {
        return service.employees();
    }

    @PostMapping("/employees")
    public Map<String,Object> saveEmployee(@RequestBody RecordRequest req) {
        return service.saveEmployee(req);
    }

    @GetMapping("/branch-inventory")
    public List<Map<String,Object>> branchInventory(@RequestParam(required=false) String storeCode) {
        return service.branchInventory(storeCode);
    }

    @PostMapping("/branch-inventory/adjust")
    public Map<String,Object> adjustBranchInventory(@RequestBody BranchStockRequest req) {
        return service.adjustBranchInventory(req);
    }

    @GetMapping("/transfers")
    public List<Map<String,Object>> transfers() {
        return service.transfers();
    }

    @PostMapping("/transfers")
    public Map<String,Object> createTransfer(@RequestBody TransferRequest req) {
        return service.createTransfer(req);
    }

    @PostMapping("/transfers/{id}/dispatch")
    public Map<String,Object> dispatchTransfer(@PathVariable long id) {
        return service.dispatchTransfer(id);
    }

    @PostMapping("/transfers/{id}/receive")
    public Map<String,Object> receiveTransfer(@PathVariable long id) {
        return service.receiveTransfer(id);
    }

    @GetMapping("/branch-stock-movements")
    public List<Map<String,Object>> branchMovements(@RequestParam(required=false) String storeCode) {
        return service.branchMovements(storeCode);
    }

    @GetMapping("/barcode/lookup")
    public Map<String,Object> barcodeLookup(@RequestParam String code) {
        return service.barcodeLookup(code);
    }

    @PostMapping("/barcode/labels")
    public Map<String,Object> createBarcodeLabel(@RequestBody RecordRequest req) {
        return service.createBarcodeLabel(req);
    }

    @GetMapping("/loyalty/{customerKey}")
    public Map<String,Object> loyaltyAccount(@PathVariable String customerKey) {
        return service.loyaltyAccount(customerKey);
    }

    @PostMapping("/loyalty")
    public Map<String,Object> loyaltyEntry(@RequestBody LoyaltyRequest req) {
        return service.loyaltyEntry(req);
    }

}
