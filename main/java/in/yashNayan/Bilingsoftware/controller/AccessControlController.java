package in.yashNayan.Bilingsoftware.controller;

import in.yashNayan.Bilingsoftware.service.AccessControlService;
import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.dto.request.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/erp/phase8")
@RequiredArgsConstructor
public class AccessControlController {
    private final AccessControlService service;

    @GetMapping("/permissions")
    public List<Map<String,Object>> permissions() {
        return service.permissions();
    }

    @GetMapping("/roles")
    public List<Map<String,Object>> roles() {
        return service.roles();
    }

    @PostMapping("/roles")
    public Map<String,Object> saveRole(@RequestBody RoleRequest request) {
        return service.saveRole(request);
    }

    @GetMapping("/user-roles")
    public List<Map<String,Object>> userRoles() {
        return service.userRoles();
    }

    @PostMapping("/user-roles")
    public Map<String,Object> assignRole(@RequestBody UserRoleRequest request) {
        return service.assignRole(request);
    }

    @GetMapping("/my-permissions")
    public Map<String,Object> myPermissions() {
        return service.myPermissions();
    }

    @PostMapping("/branch-checkout")
    public Map<String,Object> branchCheckout(@RequestBody BranchCheckoutRequest request) {
        return service.branchCheckout(request);
    }

    @GetMapping("/branch-invoices")
    public List<Map<String,Object>> branchInvoices(@RequestParam(required=false) String storeCode) {
        return service.branchInvoices(storeCode);
    }

    @GetMapping("/profitability")
    public List<Map<String,Object>> profitability(@RequestParam(required=false) String from,@RequestParam(required=false) String to) {
        return service.profitability(from, to);
    }

    @GetMapping("/notifications")
    public List<Map<String,Object>> notifications(@RequestParam(required=false) String storeCode) {
        return service.notifications(storeCode);
    }

    @PostMapping("/notifications/generate-stock-alerts")
    public Map<String,Object> generateStockAlerts(@RequestBody(required=false) StoreRequest request) {
        return service.generateStockAlerts(request);
    }

    @PostMapping("/notifications/{id}/read")
    public Map<String,Object> markNotificationRead(@PathVariable long id) {
        return service.markNotificationRead(id);
    }

    @GetMapping("/barcode-labels")
    public List<Map<String,Object>> barcodeLabels() {
        return service.barcodeLabels();
    }

    @PostMapping("/barcode-labels")
    public Map<String,Object> createBarcodeLabelJob(@RequestBody BarcodeJobRequest request) {
        return service.createBarcodeLabelJob(request);
    }

}
