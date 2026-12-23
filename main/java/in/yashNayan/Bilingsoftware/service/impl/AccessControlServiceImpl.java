
package in.yashNayan.Bilingsoftware.service.impl;

import in.yashNayan.Bilingsoftware.dto.request.*;
import in.yashNayan.Bilingsoftware.service.AccessControlService;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import in.yashNayan.Bilingsoftware.service.AccountingPostingService;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import in.yashNayan.Bilingsoftware.repository.AccessControlRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AccessControlServiceImpl implements AccessControlService {

    private final AccessControlRepository jdbc;
    private final ObjectMapper mapper;
    private final AccountingPostingService accounting;

    // =========================================================
    // PERMISSIONS
    // =========================================================

    @Override
    public List<Map<String, Object>> permissions() {
        requirePermission("USER_MANAGE");

        return jdbc.query(
                "SELECT permission_code, permission_name, module_key " +
                        "FROM erp_permission ORDER BY module_key, permission_code",
                (rs, n) -> Map.of(
                        "code", rs.getString(1),
                        "name", rs.getString(2),
                        "module", rs.getString(3)
                )
        );
    }

    // =========================================================
    // ROLES
    // =========================================================

    @Override
    public List<Map<String, Object>> roles() {
        requirePermission("USER_MANAGE");

        List<Map<String, Object>> result = jdbc.query(
                "SELECT role_code, role_name, description, active " +
                        "FROM erp_role ORDER BY role_name",
                (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("roleCode", rs.getString("role_code"));
                    m.put("roleName", rs.getString("role_name"));
                    m.put("description", rs.getString("description"));
                    m.put("active", rs.getBoolean("active"));
                    return m;
                }
        );

        for (Map<String, Object> role : result) {
            role.put(
                    "permissionCodes",
                    jdbc.queryForList(
                            "SELECT permission_code FROM erp_role_permission " +
                                    "WHERE role_code = ? ORDER BY permission_code",
                            String.class,
                            role.get("roleCode")
                    )
            );
        }

        return result;
    }

    @Override
    @Transactional
    public Map<String, Object> saveRole(RoleRequest request) {
        requirePlatformAdmin();

        if (request == null || blank(request.roleCode) || blank(request.roleName)) {
            throw bad("roleCode and roleName are required");
        }

        String code = request.roleCode.trim().toUpperCase(Locale.ROOT);

        jdbc.update(AccessControlRepository.Query.Q001,
                code,
                request.roleName.trim(),
                request.description,
                request.active == null || request.active
        );

        jdbc.update(AccessControlRepository.Query.Q002,
                code
        );

        if (request.permissionCodes != null) {
            for (String permission : request.permissionCodes) {
                if (!blank(permission)) {
                    jdbc.update(
                            "INSERT INTO erp_role_permission(role_code, permission_code) " +
                                    "VALUES (?, ?) ON CONFLICT DO NOTHING",
                            code,
                            permission
                    );
                }
            }
        }

        audit(
                "ROLE_UPDATED",
                "ROLE",
                code,
                Map.of(
                        "permissions",
                        request.permissionCodes == null
                                ? List.of()
                                : request.permissionCodes
                )
        );

        return Map.of("success", true, "roleCode", code);
    }

    // =========================================================
    // USER ROLE ASSIGNMENT
    // =========================================================

    @Override
    public List<Map<String, Object>> userRoles() {
        requirePermission("USER_MANAGE");

        return jdbc.query(
                "SELECT username, role_code, store_code, active, assigned_at " +
                        "FROM erp_user_role ORDER BY username",
                (rs, n) -> Map.of(
                        "username", rs.getString("username"),
                        "roleCode", rs.getString("role_code"),
                        "storeCode", Objects.toString(rs.getString("store_code"), ""),
                        "active", rs.getBoolean("active"),
                        "assignedAt", rs.getTimestamp("assigned_at").toInstant().toString()
                )
        );
    }

    @Override
    @Transactional
    public Map<String, Object> assignRole(UserRoleRequest request) {
        requirePlatformAdmin();

        if (request == null || blank(request.username) || blank(request.roleCode)) {
            throw bad("username and roleCode are required");
        }

        Integer roleCount = jdbc.queryForObject(AccessControlRepository.Query.Q003,
                Integer.class,
                request.roleCode
        );

        if (roleCount == null || roleCount == 0) {
            throw bad("Active role not found");
        }

        jdbc.update(AccessControlRepository.Query.Q004,
                request.username.trim(),
                request.roleCode,
                request.storeCode,
                request.active == null || request.active
        );

        audit(
                "USER_ROLE_ASSIGNED",
                "USER",
                request.username,
                Map.of(
                        "roleCode", request.roleCode,
                        "storeCode", Objects.toString(request.storeCode, "")
                )
        );

        return Map.of(
                "success", true,
                "username", request.username,
                "roleCode", request.roleCode
        );
    }

    // =========================================================
    // CURRENT USER PERMISSIONS
    // =========================================================

    @Override
    public Map<String, Object> myPermissions() {
        Authentication auth = currentAuth();

        if (isSpringAdmin(auth)) {
            return Map.of(
                    "username", auth.getName(),
                    "roleCode", "ADMIN",
                    "permissions",
                    jdbc.queryForList(AccessControlRepository.Query.Q005,
                            String.class
                    )
            );
        }

        List<String> perms = jdbc.queryForList(AccessControlRepository.Query.Q006,
                String.class,
                auth.getName()
        );

        return Map.of(
                "username", auth.getName(),
                "permissions", perms
        );
    }

    // =========================================================
    // BRANCH POS CHECKOUT
    // =========================================================

    @Override
    @Transactional
    public Map<String, Object> branchCheckout(BranchCheckoutRequest request) {

        requirePermission("POS_CHECKOUT");

        if (request == null || blank(request.storeCode)
                || request.items == null || request.items.isEmpty()) {
            throw bad("storeCode and at least one item are required");
        }

        assertStoreAccess(request.storeCode);

        Integer storeCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_record " +
                        "WHERE module_key = 'stores' AND payload->>'code' = ?",
                Integer.class,
                request.storeCode
        );

        if (storeCount == null || storeCount == 0) {
            throw bad("Store not found");
        }

        String invoiceNo = "BR-" +
                LocalDate.now().toString().replace("-", "") + "-" +
                UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal tax = BigDecimal.ZERO;
        BigDecimal cost = BigDecimal.ZERO;

        List<Map<String, Object>> lines = new ArrayList<>();

        for (BranchCheckoutItem item : request.items) {

            if (item == null || blank(item.productId)
                    || item.quantity == null || item.quantity.signum() <= 0) {
                throw bad("Each item requires productId and positive quantity");
            }

            List<String> productRows = jdbc.query(
                    "SELECT payload::text FROM erp_record " +
                            "WHERE module_key = 'products' AND record_key = ? FOR UPDATE",
                    (rs, n) -> rs.getString(1),
                    item.productId
            );

            if (productRows.isEmpty()) {
                throw bad("Product not found: " + item.productId);
            }

            try {
                JsonNode p = mapper.readTree(productRows.get(0));

                String name = p.path("name").asText("Product");

                BigDecimal price = decimal(p.get("sellingPrice"));
                BigDecimal unitCost = decimal(p.get("costPrice"));
                BigDecimal rate = decimal(p.get("gstRate"));

                List<BigDecimal> stockRows = jdbc.query(
                        "SELECT quantity FROM erp_store_inventory " +
                                "WHERE store_code = ? AND product_id = ? FOR UPDATE",
                        (rs, n) -> rs.getBigDecimal(1),
                        request.storeCode,
                        item.productId
                );

                if (stockRows.isEmpty()) {
                    throw bad("Branch stock is not configured for " + name +
                            ". Add stock to this branch first.");
                }

                BigDecimal available = stockRows.get(0);

                if (available.compareTo(item.quantity) < 0) {
                    throw bad("Insufficient branch stock for " + name +
                            ". Available: " + available);
                }

                jdbc.update(
                        "UPDATE erp_store_inventory " +
                                "SET quantity = quantity - ?, updated_at = CURRENT_TIMESTAMP " +
                                "WHERE store_code = ? AND product_id = ?",
                        item.quantity,
                        request.storeCode,
                        item.productId
                );

                jdbc.update(
                        "INSERT INTO erp_phase7_stock_movement " +
                                "(store_code, product_id, product_name, movement_type, quantity, reference_no, note) " +
                                "VALUES (?, ?, ?, ?, ?, ?, ?)",
                        request.storeCode,
                        item.productId,
                        name,
                        "BRANCH_SALE",
                        item.quantity.negate(),
                        invoiceNo,
                        "Phase 8 branch POS checkout"
                );

                BigDecimal lineSubtotal = price.multiply(item.quantity)
                        .setScale(2, RoundingMode.HALF_UP);

                BigDecimal lineTax = lineSubtotal.multiply(rate)
                        .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);

                BigDecimal lineCost = unitCost.multiply(item.quantity)
                        .setScale(2, RoundingMode.HALF_UP);

                Map<String, Object> line = new LinkedHashMap<>();

                line.put("productId", item.productId);
                line.put("productName", name);
                line.put("quantity", item.quantity);
                line.put("unitPrice", price);
                line.put("costPrice", unitCost);
                line.put("costTotal", lineCost);
                line.put("gstRate", rate);
                line.put("taxAmount", lineTax);
                line.put("lineSubtotal", lineSubtotal);
                line.put("lineTotal", lineSubtotal.add(lineTax));

                lines.add(line);

                subtotal = subtotal.add(lineSubtotal);
                tax = tax.add(lineTax);
                cost = cost.add(lineCost);

            } catch (ResponseStatusException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException(
                        "Could not process branch product " + item.productId,
                        e
                );
            }
        }

        BigDecimal discount = request.discount == null
                ? BigDecimal.ZERO
                : request.discount;

        if (discount.signum() < 0 || discount.compareTo(subtotal) > 0) {
            throw bad("Discount must be between zero and subtotal");
        }

        long redeem = request.redeemPoints == null ? 0 : request.redeemPoints;

        if (redeem < 0) {
            throw bad("redeemPoints cannot be negative");
        }

        String customerKey = blank(request.customerKey)
                ? null
                : request.customerKey.trim();

        String customerName = blank(request.customerName)
                ? "Walk-in Customer"
                : request.customerName.trim();

        BigDecimal redeemValue = BigDecimal.valueOf(redeem);

        if (redeem > 0) {

            if (customerKey == null) {
                throw bad("Customer key is required to redeem loyalty points");
            }

            Long balance = jdbc.queryForObject(
                    "SELECT COALESCE(SUM(points), 0) " +
                            "FROM erp_loyalty_ledger WHERE customer_key = ?",
                    Long.class,
                    customerKey
            );

            if (balance == null || balance < redeem) {
                throw bad("Insufficient loyalty points");
            }

            BigDecimal maxRedeem = subtotal.subtract(discount)
                    .max(BigDecimal.ZERO);

            if (redeemValue.compareTo(maxRedeem) > 0) {
                throw bad("Redemption cannot exceed taxable subtotal after discount");
            }

            jdbc.update(
                    "INSERT INTO erp_loyalty_ledger " +
                            "(customer_key, customer_name, entry_type, points, reference_no, note) " +
                            "VALUES (?, ?, ?, ?, ?, ?)",
                    customerKey,
                    customerName,
                    "REDEEM",
                    -redeem,
                    invoiceNo,
                    "Redeemed at branch POS"
            );
        }

        BigDecimal grand = subtotal.subtract(discount)
                .subtract(redeemValue)
                .add(tax);

        String method = blank(request.paymentMethod)
                ? "CASH"
                : request.paymentMethod.trim().toUpperCase(Locale.ROOT);

        if (!Set.of(
                "CASH", "UPI", "CARD", "BANK",
                "BANK_TRANSFER", "CREDIT", "RAZORPAY"
        ).contains(method)) {
            throw bad("Unsupported payment method");
        }

        try {

            jdbc.update(AccessControlRepository.Query.Q007,
                    invoiceNo,
                    request.storeCode,
                    currentAuth().getName(),
                    customerName,
                    customerKey,
                    subtotal,
                    discount,
                    tax,
                    redeem,
                    grand,
                    method,
                    mapper.writeValueAsString(lines)
            );

            accounting.postSale(
                    "BRANCH-" + invoiceNo,
                    LocalDate.now(),
                    subtotal,
                    discount.add(redeemValue),
                    tax,
                    method,
                    cost
            );

            if ("CREDIT".equals(method)) {

                if (customerKey == null) {
                    throw bad("Customer key is required for a credit sale");
                }

                jdbc.update(AccessControlRepository.Query.Q008,
                        customerKey,
                        customerName,
                        grand,
                        invoiceNo
                );
            }

            if (customerKey != null) {

                long earned = grand.divideToIntegralValue(
                        new BigDecimal("100")
                ).longValue();

                if (earned > 0) {
                    jdbc.update(
                            "INSERT INTO erp_loyalty_ledger " +
                                    "(customer_key, customer_name, entry_type, points, reference_no, note) " +
                                    "VALUES (?, ?, ?, ?, ?, ?)",
                            customerKey,
                            customerName,
                            "EARN",
                            earned,
                            invoiceNo,
                            "Automatic points from branch POS sale"
                    );
                }
            }

            audit(
                    "BRANCH_POS_CHECKOUT",
                    "BRANCH_INVOICE",
                    invoiceNo,
                    Map.of(
                            "storeCode", request.storeCode,
                            "grandTotal", grand,
                            "redeemedPoints", redeem
                    )
            );

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Branch checkout could not be saved",
                    e
            );
        }

        // LinkedHashMap supports more than 10 entries.
        Map<String, Object> response = new LinkedHashMap<>();

        response.put("success", true);
        response.put("invoiceNo", invoiceNo);
        response.put("storeCode", request.storeCode);
        response.put("customerName", customerName);
        response.put("subtotal", subtotal);
        response.put("discount", discount);
        response.put("taxTotal", tax);
        response.put("redeemedPoints", redeem);
        response.put("grandTotal", grand);
        response.put("paymentMethod", method);
        response.put("items", lines);

        return response;
    }

    // =========================================================
    // BRANCH INVOICES
    // =========================================================

    @Override
    public List<Map<String, Object>> branchInvoices(String storeCode) {

        requirePermission("DASHBOARD_VIEW");

        String scope = storeScope();

        if (!blank(storeCode)) {
            assertStoreAccess(storeCode);
            scope = storeCode;
        }

        String sql = "SELECT invoice_no, store_code, cashier_username, " +
                "customer_name, subtotal, discount, tax_total, loyalty_redeemed, " +
                "grand_total, payment_method, created_at " +
                "FROM erp_branch_pos_invoice" +
                (scope == null ? "" : " WHERE store_code = ?") +
                " ORDER BY created_at DESC LIMIT 500";

        return scope == null
                ? jdbc.query(sql, (rs, n) -> invoiceRow(rs))
                : jdbc.query(sql, (rs, n) -> invoiceRow(rs), scope);
    }

    // =========================================================
    // PROFITABILITY
    // =========================================================

    @Override
    public List<Map<String, Object>> profitability(String from, String to) {

        requirePermission("ACCOUNTING_VIEW");

        LocalDate start = parseDate(
                from,
                LocalDate.now().withDayOfMonth(1)
        );

        LocalDate end = parseDate(to, LocalDate.now());

        if (end.isBefore(start)) {
            throw bad("to date must be on or after from date");
        }

        String scope = storeScope();

        return jdbc.query(AccessControlRepository.Query.Q009,
                (rs, n) -> Map.of(
                        "storeCode", rs.getString("store_code"),
                        "invoiceCount", rs.getLong("invoice_count"),
                        "netSales", rs.getBigDecimal("net_sales"),
                        "taxTotal", rs.getBigDecimal("tax_total"),
                        "grossCollected", rs.getBigDecimal("gross_collected"),
                        "costTotal", rs.getBigDecimal("cost_total"),
                        "grossProfit", rs.getBigDecimal("gross_profit")
                ),
                start, end, scope, scope
        );
    }

    // =========================================================
    // NOTIFICATIONS
    // =========================================================

    @Override
    public List<Map<String, Object>> notifications(String storeCode) {

        requirePermission("ALERTS_MANAGE");

        String scope = storeScope();

        if (!blank(storeCode)) {
            assertStoreAccess(storeCode);
            scope = storeCode;
        }

        String sql = "SELECT id, store_code, notification_type, title, message, " +
                "severity, is_read, created_at FROM erp_phase8_notification" +
                (scope == null ? "" : " WHERE store_code = ? OR store_code IS NULL") +
                " ORDER BY is_read, created_at DESC LIMIT 300";

        return scope == null
                ? jdbc.query(sql, (rs, n) -> notificationRow(rs))
                : jdbc.query(sql, (rs, n) -> notificationRow(rs), scope);
    }

    // =========================================================
    // GENERATE STOCK ALERTS
    // =========================================================

    @Override
    @Transactional
    public Map<String, Object> generateStockAlerts(StoreRequest request) {

        requirePermission("ALERTS_MANAGE");

        String store = request == null ? null : request.storeCode;

        String assigned = storeScope();

        if (!blank(store)) {
            assertStoreAccess(store);
        } else if (assigned != null) {
            store = assigned;
        }

        List<Map<String, Object>> low = jdbc.query(AccessControlRepository.Query.Q010,
                (rs, n) -> Map.of(
                        "storeCode", rs.getString("store_code"),
                        "productId", rs.getString("product_id"),
                        "productName", rs.getString("product_name"),
                        "quantity", rs.getBigDecimal("quantity"),
                        "reorderLevel", rs.getBigDecimal("reorder_level")
                ),
                store, store
        );

        int created = 0;

        for (Map<String, Object> item : low) {

            String key = "LOW:" +
                    item.get("storeCode") + ":" +
                    item.get("productId") + ":" +
                    LocalDate.now();

            int n = jdbc.update(AccessControlRepository.Query.Q011,
                    key,
                    item.get("storeCode"),
                    item.get("productName"),
                    item.get("quantity"),
                    item.get("reorderLevel")
            );

            created += n;
        }

        return Map.of(
                "success", true,
                "lowStockItems", low.size(),
                "newNotifications", created
        );
    }

    // =========================================================
    // MARK NOTIFICATION READ
    // =========================================================

    @Override
    public Map<String, Object> markNotificationRead(long id) {

        requirePermission("ALERTS_MANAGE");

        String scope = storeScope();

        int changed = scope == null
                ? jdbc.update(
                "UPDATE erp_phase8_notification " +
                "SET is_read = TRUE, read_at = CURRENT_TIMESTAMP WHERE id = ?",
                id
        )
                : jdbc.update(
                "UPDATE erp_phase8_notification " +
                "SET is_read = TRUE, read_at = CURRENT_TIMESTAMP " +
                "WHERE id = ? AND (store_code = ? OR store_code IS NULL)",
                id,
                scope
        );

        if (changed == 0) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Notification not found"
            );
        }

        return Map.of("success", true, "id", id);
    }

    // =========================================================
    // BARCODE LABELS
    // =========================================================

    @Override
    public List<Map<String, Object>> barcodeLabels() {

        requirePermission("BARCODE_PRINT");

        String scope = storeScope();

        String sql = "SELECT job_no, store_code, product_id, barcode, copies, " +
                "created_by, created_at FROM erp_barcode_label_job" +
                (scope == null ? "" : " WHERE store_code = ? OR store_code IS NULL") +
                " ORDER BY created_at DESC LIMIT 100";

        return scope == null
                ? jdbc.query(sql, (rs, n) -> Map.of(
                "jobNo", rs.getString("job_no"),
                "storeCode", Objects.toString(rs.getString("store_code"), ""),
                "productId", rs.getString("product_id"),
                "barcode", rs.getString("barcode"),
                "copies", rs.getInt("copies"),
                "createdBy", rs.getString("created_by"),
                "createdAt", rs.getTimestamp("created_at").toInstant().toString()
        ))
                : jdbc.query(sql, (rs, n) -> Map.of(
                "jobNo", rs.getString("job_no"),
                "storeCode", Objects.toString(rs.getString("store_code"), ""),
                "productId", rs.getString("product_id"),
                "barcode", rs.getString("barcode"),
                "copies", rs.getInt("copies"),
                "createdBy", rs.getString("created_by"),
                "createdAt", rs.getTimestamp("created_at").toInstant().toString()
        ), scope);
    }

    // =========================================================
    // CREATE BARCODE LABEL JOB
    // =========================================================

    @Override
    public Map<String, Object> createBarcodeLabelJob(BarcodeJobRequest request) {

        requirePermission("BARCODE_PRINT");

        if (request == null || blank(request.productId)
                || request.copies == null
                || request.copies < 1
                || request.copies > 500) {
            throw bad("productId and copies between 1 and 500 are required");
        }

        String labelStore = request.storeCode;
        String assigned = storeScope();

        if (!blank(labelStore)) {
            assertStoreAccess(labelStore);
        } else if (assigned != null) {
            labelStore = assigned;
        }

        List<String> rows = jdbc.query(
                "SELECT payload::text FROM erp_record " +
                        "WHERE module_key = 'products' AND record_key = ?",
                (rs, n) -> rs.getString(1),
                request.productId
        );

        if (rows.isEmpty()) {
            throw bad("Product not found");
        }

        try {

            JsonNode p = mapper.readTree(rows.get(0));

            String barcode = blank(request.barcode)
                    ? p.path("barcode").asText("")
                    : request.barcode.trim();

            if (blank(barcode)) {
                throw bad("Product barcode is missing");
            }

            String job = "LBL-" +
                    UUID.randomUUID().toString().substring(0, 10).toUpperCase(Locale.ROOT);

            jdbc.update(
                    "INSERT INTO erp_barcode_label_job " +
                            "(job_no, store_code, product_id, barcode, copies, created_by) " +
                            "VALUES (?, ?, ?, ?, ?, ?)",
                    job,
                    labelStore,
                    request.productId,
                    barcode,
                    request.copies,
                    currentAuth().getName()
            );

            audit(
                    "BARCODE_LABEL_JOB",
                    "PRODUCT",
                    request.productId,
                    Map.of("jobNo", job, "copies", request.copies)
            );

            return Map.of(
                    "success", true,
                    "jobNo", job,
                    "productId", request.productId,
                    "productName", p.path("name").asText("Product"),
                    "sku", p.path("sku").asText(""),
                    "barcode", barcode,
                    "sellingPrice", decimal(p.get("sellingPrice")),
                    "copies", request.copies
            );

        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Could not create barcode label job",
                    e
            );
        }
    }

    // =========================================================
    // SECURITY AND AUTHORIZATION
    // =========================================================

    private void requirePlatformAdmin() {

        Authentication auth = currentAuth();

        if (!isSpringAdmin(auth)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Platform administrator access required"
            );
        }
    }

    private void requirePermission(String permission) {

        Authentication auth = currentAuth();

        if (isSpringAdmin(auth)) {
            return;
        }

        Integer count = jdbc.queryForObject(AccessControlRepository.Query.Q012,
                Integer.class,
                auth.getName(),
                permission
        );

        if (count == null || count == 0) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Missing permission: " + permission
            );
        }
    }

    private String storeScope() {

        Authentication auth = currentAuth();

        if (isSpringAdmin(auth)) {
            return null;
        }

        List<String> assigned = jdbc.query(
                "SELECT store_code FROM erp_user_role " +
                        "WHERE username = ? AND active = TRUE",
                (rs, n) -> rs.getString(1),
                auth.getName()
        );

        if (assigned.isEmpty() || blank(assigned.get(0))) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Assign this user to a store before accessing branch data"
            );
        }

        return assigned.get(0);
    }

    private void assertStoreAccess(String storeCode) {

        Authentication auth = currentAuth();

        if (isSpringAdmin(auth)) {
            return;
        }

        List<String> assigned = jdbc.query(
                "SELECT store_code FROM erp_user_role " +
                        "WHERE username = ? AND active = TRUE",
                (rs, n) -> rs.getString(1),
                auth.getName()
        );

        if (assigned.isEmpty()
                || blank(assigned.get(0))
                || !storeCode.equals(assigned.get(0))) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You do not have access to this store"
            );
        }
    }

    private Authentication currentAuth() {

        Authentication auth =
                SecurityContextHolder.getContext().getAuthentication();

        if (auth == null || !auth.isAuthenticated()
                || "anonymousUser".equals(auth.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        return auth;
    }

    private boolean isSpringAdmin(Authentication auth) {

        if (auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            return true;
        }

        try {

            Integer count = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM erp_user_role " +
                            "WHERE username = ? AND role_code = 'ADMIN' AND active = TRUE",
                    Integer.class,
                    auth.getName()
            );

            return count != null && count > 0;

        } catch (Exception ignored) {
            return false;
        }
    }

    // =========================================================
    // AUDIT
    // =========================================================

    private void audit(
            String action,
            String entity,
            String ref,
            Map<String, ?> details
    ) {

        try {

            jdbc.update(
                    "INSERT INTO erp_phase7_audit " +
                            "(action_type, entity_type, entity_reference, details) " +
                            "VALUES (?, ?, ?, CAST(? AS jsonb))",
                    action,
                    entity,
                    ref,
                    mapper.writeValueAsString(details)
            );

        } catch (Exception e) {
            throw new IllegalStateException("Audit write failed", e);
        }
    }

    // =========================================================
    // HELPER METHODS
    // =========================================================

    private static BigDecimal decimal(JsonNode node) {

        if (node == null || node.isNull() || node.asText().isBlank()) {
            return BigDecimal.ZERO;
        }

        try {
            return new BigDecimal(node.asText());
        } catch (Exception e) {
            throw bad("Invalid product amount");
        }
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                message
        );
    }

    private static LocalDate parseDate(
            String value,
            LocalDate fallback
    ) {
        return blank(value) ? fallback : LocalDate.parse(value);
    }

    private static Map<String, Object> invoiceRow(
            java.sql.ResultSet rs
    ) throws java.sql.SQLException {

        Map<String, Object> m = new LinkedHashMap<>();

        m.put("invoiceNo", rs.getString("invoice_no"));
        m.put("storeCode", rs.getString("store_code"));
        m.put("cashier", rs.getString("cashier_username"));
        m.put("customerName", rs.getString("customer_name"));
        m.put("subtotal", rs.getBigDecimal("subtotal"));
        m.put("discount", rs.getBigDecimal("discount"));
        m.put("taxTotal", rs.getBigDecimal("tax_total"));
        m.put("loyaltyRedeemed", rs.getLong("loyalty_redeemed"));
        m.put("grandTotal", rs.getBigDecimal("grand_total"));
        m.put("paymentMethod", rs.getString("payment_method"));
        m.put("createdAt", rs.getTimestamp("created_at").toInstant().toString());

        return m;
    }

    private static Map<String, Object> notificationRow(
            java.sql.ResultSet rs
    ) throws java.sql.SQLException {

        Map<String, Object> m = new LinkedHashMap<>();

        m.put("id", rs.getLong("id"));
        m.put("storeCode", rs.getString("store_code"));
        m.put("type", rs.getString("notification_type"));
        m.put("title", rs.getString("title"));
        m.put("message", rs.getString("message"));
        m.put("severity", rs.getString("severity"));
        m.put("read", rs.getBoolean("is_read"));
        m.put("createdAt", rs.getTimestamp("created_at").toInstant().toString());

        return m;
    }
}
