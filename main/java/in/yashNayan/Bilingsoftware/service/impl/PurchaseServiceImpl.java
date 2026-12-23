package in.yashNayan.Bilingsoftware.service.impl;

import in.yashNayan.Bilingsoftware.dto.request.PurchaseRequest;
import in.yashNayan.Bilingsoftware.dto.request.PurchaseItem;
import in.yashNayan.Bilingsoftware.dto.request.SupplierPaymentRequest;
import in.yashNayan.Bilingsoftware.entity.ErpRecordEntity;
import in.yashNayan.Bilingsoftware.entity.PurchaseOrderEntity;
import in.yashNayan.Bilingsoftware.entity.StockLedgerEntity;
import in.yashNayan.Bilingsoftware.entity.SupplierLedgerEntity;
import in.yashNayan.Bilingsoftware.entity.SupplierPaymentEntity;
import in.yashNayan.Bilingsoftware.repository.ErpRecordRepository;
import in.yashNayan.Bilingsoftware.repository.PurchaseOrderRepository;
import in.yashNayan.Bilingsoftware.repository.StockLedgerRepository;
import in.yashNayan.Bilingsoftware.repository.SupplierLedgerRepository;
import in.yashNayan.Bilingsoftware.repository.SupplierPaymentRepository;
import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.service.PurchaseService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PurchaseServiceImpl implements PurchaseService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierLedgerRepository supplierLedgerRepository;
    private final SupplierPaymentRepository supplierPaymentRepository;
    private final StockLedgerRepository stockLedgerRepository;
    private final ErpRecordRepository erpRecordRepository;
    private final ObjectMapper objectMapper;
    private final AccountingPostingService accountingPostingService;

    @Override
    public List<Map<String, Object>> listPurchases() {
        return purchaseOrderRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::purchaseToResponse).toList();
    }

    @Override
    public List<Map<String, Object>> supplierBalances() {
        List<ErpRecordEntity> suppliers = erpRecordRepository.findAllByModuleKeyOrderByUpdatedAtDesc("suppliers");
        return suppliers.stream().map(supplier -> {
            BigDecimal outstanding = supplierLedgerRepository
                    .findAllBySupplierIdOrderByCreatedAtDesc(supplier.getRecordKey()).stream()
                    .map(entry -> entry.getDebit().subtract(entry.getCredit()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", supplier.getRecordKey());
            row.put("data", supplier.getPayload());
            row.put("outstanding", outstanding);
            return row;
        }).toList();
    }

    @Override
    public List<Map<String, Object>> supplierLedger(String supplierId) {
        List<SupplierLedgerEntity> entries = blank(supplierId)
                ? supplierLedgerRepository.findTop500ByOrderByCreatedAtDesc()
                : supplierLedgerRepository.findAllBySupplierIdOrderByCreatedAtDesc(supplierId);
        return entries.stream().limit(500).map(this::ledgerToResponse).toList();
    }

    @Override
    @Transactional
    public Map<String, Object> createPurchase(PurchaseRequest request) {
        if (request == null || blank(request.getSupplierId())
                || request.getItems() == null || request.getItems().isEmpty()) {
            throw bad("Supplier and at least one purchase item are required");
        }

        ErpRecordEntity supplierRecord = erpRecordRepository
                .findByModuleKeyAndRecordKey("suppliers", request.getSupplierId())
                .orElseThrow(() -> bad("Supplier not found: " + request.getSupplierId()));
        String supplierName = supplierName(supplierRecord.getPayload());
        String purchaseNo = "PO-" + LocalDate.now().toString().replace("-", "") + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal taxTotal = BigDecimal.ZERO;
        List<Map<String, Object>> lines = new ArrayList<>();

        for (PurchaseItem item : request.getItems()) {
            if (blank(item.getProductId()) || item.getQuantity() == null || item.getQuantity().signum() <= 0
                    || item.getUnitCost() == null || item.getUnitCost().signum() < 0) {
                throw bad("Each line requires productId, positive quantity and non-negative unitCost");
            }
            ErpRecordEntity productRecord = erpRecordRepository
                    .findByModuleKeyAndRecordKey("products", item.getProductId())
                    .orElseThrow(() -> bad("Product not found: " + item.getProductId()));
            JsonNode product = productRecord.getPayload();
            BigDecimal gst = item.getGstRate() == null ? number(product.get("gstRate")) : item.getGstRate();
            if (gst.signum() < 0 || gst.compareTo(new BigDecimal("100")) > 0) {
                throw bad("GST rate must be between 0 and 100");
            }
            BigDecimal lineBase = item.getQuantity().multiply(item.getUnitCost()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineTax = lineBase.multiply(gst).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("productId", item.getProductId());
            line.put("productName", product.path("name").asText("Product"));
            line.put("quantity", item.getQuantity());
            line.put("unitCost", item.getUnitCost());
            line.put("gstRate", gst);
            line.put("taxAmount", lineTax);
            line.put("lineTotal", lineBase.add(lineTax));
            lines.add(line);
            subtotal = subtotal.add(lineBase);
            taxTotal = taxTotal.add(lineTax);
        }

        BigDecimal total = subtotal.add(taxTotal);
        OffsetDateTime now = OffsetDateTime.now();
        PurchaseOrderEntity saved = purchaseOrderRepository.save(PurchaseOrderEntity.builder()
                .purchaseNo(purchaseNo)
                .supplierId(request.getSupplierId())
                .supplierName(supplierName)
                .supplierInvoiceNo(request.getSupplierInvoiceNo())
                .orderDate(request.getOrderDate() == null ? LocalDate.now() : request.getOrderDate())
                .status("ORDERED")
                .subtotal(subtotal)
                .taxTotal(taxTotal)
                .grandTotal(total)
                .itemsPayload(objectMapper.valueToTree(lines))
                .createdAt(now)
                .build());

        return Map.of("success", true, "id", saved.getId(), "purchaseNo", purchaseNo,
                "supplierId", request.getSupplierId(), "supplierName", supplierName,
                "subtotal", subtotal, "taxTotal", taxTotal, "grandTotal", total,
                "status", "ORDERED", "items", lines);
    }

    @Override
    @Transactional
    public Map<String, Object> receivePurchase(long id) {
        PurchaseOrderEntity purchase = purchaseOrderRepository.findForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found"));
        if (!"ORDERED".equals(purchase.getStatus())) {
            throw bad("Only ORDERED purchases can be received");
        }

        JsonNode items = purchase.getItemsPayload();
        if (items == null || !items.isArray()) throw bad("Purchase order items are invalid");
        for (JsonNode line : items) {
            String productId = line.path("productId").asText();
            BigDecimal quantity = number(line.get("quantity"));
            ErpRecordEntity productRecord = erpRecordRepository.findForUpdate("products", productId)
                    .orElseThrow(() -> bad("Product no longer exists: " + productId));
            ObjectNode product = (ObjectNode) productRecord.getPayload().deepCopy();
            BigDecimal oldStock = number(product.get("stock"));
            BigDecimal newStock = oldStock.add(quantity);
            product.put("stock", newStock);
            if (line.has("unitCost")) {
                BigDecimal oldCost = number(product.get("costPrice"));
                BigDecimal incomingCost = number(line.get("unitCost"));
                BigDecimal weighted = newStock.signum() == 0 ? incomingCost
                        : oldStock.multiply(oldCost).add(quantity.multiply(incomingCost))
                                .divide(newStock, 4, RoundingMode.HALF_UP);
                product.put("costPrice", weighted);
            }
            productRecord.setPayload(product);
            productRecord.setUpdatedAt(OffsetDateTime.now());
            erpRecordRepository.save(productRecord);

            stockLedgerRepository.save(StockLedgerEntity.builder()
                    .productId(productId)
                    .productName(line.path("productName").asText("Product"))
                    .movementType("PURCHASE_RECEIPT")
                    .quantity(quantity)
                    .referenceNo(purchase.getPurchaseNo())
                    .note("Goods received against purchase order")
                    .createdAt(OffsetDateTime.now())
                    .build());
        }

        purchase.setStatus("RECEIVED");
        purchase.setReceivedAt(OffsetDateTime.now());
        purchaseOrderRepository.save(purchase);

        supplierLedgerRepository.save(SupplierLedgerEntity.builder()
                .supplierId(purchase.getSupplierId())
                .supplierName(purchase.getSupplierName())
                .entryType("PURCHASE")
                .debit(purchase.getGrandTotal())
                .credit(BigDecimal.ZERO)
                .referenceNo(purchase.getPurchaseNo())
                .note("Goods receipt posted")
                .createdAt(OffsetDateTime.now())
                .build());

        accountingPostingService.postPurchase(purchase.getPurchaseNo(), LocalDate.now(),
                purchase.getSubtotal(), purchase.getTaxTotal(), purchase.getGrandTotal());

        return Map.of("success", true, "purchaseNo", purchase.getPurchaseNo(),
                "status", "RECEIVED", "stockUpdated", true,
                "supplierOutstandingAdded", purchase.getGrandTotal());
    }

    @Override
    @Transactional
    public Map<String, Object> paySupplier(SupplierPaymentRequest request) {
        if (request == null || blank(request.getSupplierId()) || request.getAmount() == null
                || request.getAmount().signum() <= 0) {
            throw bad("Supplier and positive payment amount are required");
        }
        ErpRecordEntity supplier = erpRecordRepository
                .findByModuleKeyAndRecordKey("suppliers", request.getSupplierId())
                .orElseThrow(() -> bad("Supplier not found: " + request.getSupplierId()));
        String name = supplierName(supplier.getPayload());
        BigDecimal balance = supplierLedgerRepository.findAllBySupplierIdOrderByCreatedAtDesc(request.getSupplierId())
                .stream().map(entry -> entry.getDebit().subtract(entry.getCredit()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (request.getAmount().compareTo(balance) > 0) {
            throw bad("Payment exceeds supplier outstanding balance of " + balance);
        }

        String paymentNo = "SPAY-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase(Locale.ROOT);
        String method = blank(request.getPaymentMethod()) ? "BANK_TRANSFER"
                : request.getPaymentMethod().trim().toUpperCase(Locale.ROOT);
        OffsetDateTime now = OffsetDateTime.now();

        supplierPaymentRepository.save(SupplierPaymentEntity.builder()
                .paymentNo(paymentNo).supplierId(request.getSupplierId()).supplierName(name)
                .amount(request.getAmount()).paymentMethod(method)
                .referenceNo(request.getReferenceNo()).notes(request.getNotes()).createdAt(now).build());
        supplierLedgerRepository.save(SupplierLedgerEntity.builder()
                .supplierId(request.getSupplierId()).supplierName(name).entryType("PAYMENT")
                .debit(BigDecimal.ZERO).credit(request.getAmount()).referenceNo(paymentNo)
                .note("Supplier payment - " + method).createdAt(now).build());

        accountingPostingService.postSupplierPayment(paymentNo, LocalDate.now(), request.getAmount(), method);
        return Map.of("success", true, "paymentNo", paymentNo, "amount", request.getAmount(),
                "previousOutstanding", balance, "outstanding", balance.subtract(request.getAmount()));
    }

    @Override
    public List<Map<String, Object>> payments() {
        return supplierPaymentRepository.findAllByOrderByCreatedAtDesc().stream().map(payment -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("paymentNo", payment.getPaymentNo());
            row.put("supplierId", payment.getSupplierId());
            row.put("supplierName", payment.getSupplierName());
            row.put("amount", payment.getAmount());
            row.put("paymentMethod", payment.getPaymentMethod());
            row.put("referenceNo", payment.getReferenceNo());
            row.put("notes", payment.getNotes());
            row.put("createdAt", payment.getCreatedAt());
            return row;
        }).toList();
    }

    private Map<String, Object> purchaseToResponse(PurchaseOrderEntity purchase) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", purchase.getId());
        row.put("purchaseNo", purchase.getPurchaseNo());
        row.put("supplierId", purchase.getSupplierId());
        row.put("supplierName", purchase.getSupplierName());
        row.put("supplierInvoiceNo", purchase.getSupplierInvoiceNo());
        row.put("orderDate", purchase.getOrderDate());
        row.put("status", purchase.getStatus());
        row.put("subtotal", purchase.getSubtotal());
        row.put("taxTotal", purchase.getTaxTotal());
        row.put("grandTotal", purchase.getGrandTotal());
        row.put("receivedAt", purchase.getReceivedAt());
        row.put("items", purchase.getItemsPayload());
        row.put("createdAt", purchase.getCreatedAt());
        return row;
    }

    private Map<String, Object> ledgerToResponse(SupplierLedgerEntity entry) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", entry.getId());
        row.put("supplierId", entry.getSupplierId());
        row.put("supplierName", entry.getSupplierName());
        row.put("entryType", entry.getEntryType());
        row.put("debit", entry.getDebit());
        row.put("credit", entry.getCredit());
        row.put("referenceNo", entry.getReferenceNo());
        row.put("note", entry.getNote());
        row.put("createdAt", entry.getCreatedAt());
        return row;
    }

    private String supplierName(JsonNode supplier) {
        String name = supplier == null ? null : supplier.path("name").asText(null);
        if (blank(name)) throw bad("Supplier record must contain a name");
        return name;
    }

    private static BigDecimal number(JsonNode node) {
        if (node == null || node.isNull() || node.asText().isBlank()) return BigDecimal.ZERO;
        try { return new BigDecimal(node.asText()); }
        catch (Exception exception) { throw bad("Invalid numeric value"); }
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }
    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
