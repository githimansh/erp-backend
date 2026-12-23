package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.dto.request.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

public interface AccessControlService {
    List<Map<String,Object>> permissions();
    List<Map<String,Object>> roles();
    Map<String,Object> saveRole(RoleRequest request);
    List<Map<String,Object>> userRoles();
    Map<String,Object> assignRole(UserRoleRequest request);
    Map<String,Object> myPermissions();
    Map<String,Object> branchCheckout(BranchCheckoutRequest request);
    List<Map<String,Object>> branchInvoices(String storeCode);
    List<Map<String,Object>> profitability(String from, String to);
    List<Map<String,Object>> notifications(String storeCode);
    Map<String,Object> generateStockAlerts(StoreRequest request);
    Map<String,Object> markNotificationRead(long id);
    List<Map<String,Object>> barcodeLabels();
    Map<String,Object> createBarcodeLabelJob(BarcodeJobRequest request);
}
