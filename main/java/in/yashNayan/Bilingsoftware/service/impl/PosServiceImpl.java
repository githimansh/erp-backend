package in.yashNayan.Bilingsoftware.service.impl;

import in.yashNayan.Bilingsoftware.dto.request.CheckoutRequest;
import in.yashNayan.Bilingsoftware.dto.request.CheckoutItem;
import in.yashNayan.Bilingsoftware.dto.request.StockAdjustment;
import in.yashNayan.Bilingsoftware.entity.ErpRecordEntity;
import in.yashNayan.Bilingsoftware.entity.PosInvoiceEntity;
import in.yashNayan.Bilingsoftware.entity.StockLedgerEntity;
import in.yashNayan.Bilingsoftware.repository.ErpRecordRepository;
import in.yashNayan.Bilingsoftware.repository.PosInvoiceRepository;
import in.yashNayan.Bilingsoftware.repository.StockLedgerRepository;
import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.service.PosService;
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
public class PosServiceImpl implements PosService {

    private final PosInvoiceRepository posInvoiceRepository;
    private final StockLedgerRepository stockLedgerRepository;
    private final ErpRecordRepository erpRecordRepository;
    private final ObjectMapper objectMapper;
    private final AccountingPostingService accountingPostingService;

    private final org.springframework.jdbc.core.JdbcTemplate numbers;

    private String nextInvoiceNumber() {
        String candidate;
        do {
            candidate = numbers.queryForObject("SELECT nextval('retail_invoice_seq')::text", String.class);
        } while (Boolean.TRUE.equals(numbers.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM pos_invoice WHERE invoice_no=?)", Boolean.class, candidate)));
        return candidate;
    }

    @Override
    public List<Map<String, Object>> invoices() {
        Map<String,BigDecimal> returned = new java.util.HashMap<>();
        numbers.query("SELECT invoice_no,sum(quantity) FROM sales_return_item GROUP BY invoice_no",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> returned.put(rs.getString(1),rs.getBigDecimal(2)));
        return posInvoiceRepository.findAllByOrderByCreatedAtDesc().stream().map(invoice -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("invoiceNo", invoice.getInvoiceNo());
            row.put("customer", invoice.getCustomerName());
            row.put("customerPhone", invoice.getCustomerPhone());
            row.put("subtotal", invoice.getSubtotal());
            row.put("discount", invoice.getDiscount());
            row.put("taxTotal", invoice.getTaxTotal());
            row.put("grandTotal", invoice.getGrandTotal());
            row.put("paidAmount", invoice.getPaidAmount());
            row.put("dueAmount", invoice.getDueAmount());
            row.put("paymentMethod", invoice.getPaymentMethod());
            row.put("includeGst", invoice.getIncludeGst());
            BigDecimal sold = BigDecimal.ZERO;
            for(com.fasterxml.jackson.databind.JsonNode line : invoice.getItemsPayload()) sold = sold.add(decimal(line.get("quantity")));
            BigDecimal qty = returned.getOrDefault(invoice.getInvoiceNo(),BigDecimal.ZERO);
            row.put("returnStatus",qty.signum()==0 ? "None" : qty.compareTo(sold)>=0 ? "Full" : "Partial");
            row.put("items", invoice.getItemsPayload());
            row.put("createdAt", invoice.getCreatedAt());
            return row;
        }).toList();
    }

    @Override
    public List<Map<String, Object>> stockLedger() {
        return stockLedgerRepository.findTop500ByOrderByCreatedAtDesc().stream().map(entry -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", entry.getId());
            row.put("productId", entry.getProductId());
            row.put("productName", entry.getProductName());
            row.put("movementType", entry.getMovementType());
            row.put("quantity", entry.getQuantity());
            row.put("referenceNo", entry.getReferenceNo());
            row.put("note", entry.getNote());
            row.put("createdAt", entry.getCreatedAt());
            return row;
        }).toList();
    }

    @Override
    @Transactional
    public synchronized Map<String, Object> checkout(CheckoutRequest request) {
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw bad("At least one cart item is required");
        }

        String invoiceNo = nextInvoiceNumber();
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal taxTotal = BigDecimal.ZERO;
        BigDecimal costTotal = BigDecimal.ZERO;
        List<Map<String, Object>> lines = new ArrayList<>();

        java.util.Set<String> products = new java.util.HashSet<>();
        for (CheckoutItem item : request.getItems()) {
            if (item == null || !products.add(item.getProductId())) throw bad("Use one line per product");
            if (item.getQuantity()!=null && item.getQuantity().stripTrailingZeros().scale()>3)
                throw bad("Quantity supports up to three decimal places");
            if (blank(item.getProductId()) || item.getQuantity() == null || item.getQuantity().signum() <= 0) {
                throw bad("Each item requires a productId and positive quantity");
            }

            ErpRecordEntity productRecord = erpRecordRepository.findForUpdate("products", item.getProductId())
                    .orElseThrow(() -> bad("Product not found: " + item.getProductId()));
            ObjectNode product = requireObject(productRecord.getPayload());
            String productName = product.path("name").asText("Product");
            BigDecimal price = decimal(product.get("sellingPrice"));
            BigDecimal availableStock = decimal(product.get("stock"));
            BigDecimal gstRate = decimal(product.get("gstRate"));
            BigDecimal costPrice = decimal(product.get("costPrice"));

            if (price.signum() < 0) throw bad("Product price cannot be negative");
            if (availableStock.compareTo(item.getQuantity()) < 0) {
                throw bad("Insufficient stock for " + productName + ". Available: " + availableStock);
            }

            BigDecimal lineSubtotal = price.multiply(item.getQuantity());
            boolean includeGst = request.getIncludeGst() == null || request.getIncludeGst();
            BigDecimal lineTax = includeGst ? lineSubtotal.multiply(gstRate)
                                              .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
            product.put("stock", availableStock.subtract(item.getQuantity()));
            productRecord.setPayload(product);
            productRecord.setUpdatedAt(OffsetDateTime.now());
            erpRecordRepository.save(productRecord);

            stockLedgerRepository.save(StockLedgerEntity.builder()
                    .productId(item.getProductId())
                    .productName(productName)
                    .movementType("SALE")
                    .quantity(item.getQuantity().negate())
                    .referenceNo(invoiceNo)
                    .note("POS checkout")
                    .createdAt(OffsetDateTime.now())
                    .build());

            Map<String, Object> line = new LinkedHashMap<>();
            line.put("productId", item.getProductId());
            line.put("productName", productName);
            line.put("quantity", item.getQuantity());
            line.put("unitPrice", price);
            if (!product.path("costPrice").asText("").isBlank()) line.put("costPrice", costPrice);
            if (product.hasNonNull("hsnSac")) line.put("hsnSac",product.path("hsnSac").asText());
            line.put("gstRate", gstRate);
            line.put("taxAmount", lineTax);
            line.put("lineTotal", lineSubtotal.add(lineTax));
            lines.add(line);
            subtotal = subtotal.add(lineSubtotal);
            taxTotal = taxTotal.add(lineTax);
            costTotal = costTotal.add(costPrice.multiply(item.getQuantity()).setScale(2, RoundingMode.HALF_UP));
        }

        BigDecimal discount = request.getDiscount() == null ? BigDecimal.ZERO : request.getDiscount();
        if (discount.signum() < 0 || discount.compareTo(subtotal) > 0) {
            throw bad("Discount must be between zero and subtotal");
        }
        BigDecimal grandTotal = subtotal.subtract(discount).add(taxTotal);
        String paymentMethod = blank(request.getPaymentMethod())
                ? "CASH" : request.getPaymentMethod().trim().toUpperCase(Locale.ROOT);
        String customerName = blank(request.getCustomerName())
                ? "Walk-in Customer" : request.getCustomerName().trim();
        BigDecimal paidAmount = request.getPaidAmount() == null ? grandTotal : request.getPaidAmount();
        if (paidAmount.signum() < 0 || paidAmount.compareTo(grandTotal) > 0) {
            throw bad("Paid amount must be between zero and grand total");
        }
        BigDecimal dueAmount = grandTotal.subtract(paidAmount).setScale(2, RoundingMode.HALF_UP);
        OffsetDateTime now = OffsetDateTime.now();

        posInvoiceRepository.save(PosInvoiceEntity.builder()
                .invoiceNo(invoiceNo)
                .customerName(customerName)
                .customerPhone(request.getCustomerPhone())
                .subtotal(subtotal)
                .discount(discount)
                .taxTotal(taxTotal)
                .grandTotal(grandTotal)
                .paidAmount(paidAmount)
                .dueAmount(dueAmount)
                .includeGst(request.getIncludeGst() == null || request.getIncludeGst())
                .paymentMethod(paymentMethod)
                .itemsPayload(objectMapper.valueToTree(lines))
                .createdAt(now)
                .build());

        accountingPostingService.postSale(invoiceNo, LocalDate.now(), subtotal, discount, taxTotal,
                paymentMethod, costTotal, paidAmount, dueAmount);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("invoiceNo", invoiceNo);
        response.put("customer", customerName);
        response.put("customerPhone", request.getCustomerPhone());
        response.put("items", lines);
        response.put("subtotal", subtotal);
        response.put("discount", discount);
        response.put("taxTotal", taxTotal);
        response.put("grandTotal", grandTotal);
        response.put("paidAmount", paidAmount);
        response.put("dueAmount", dueAmount);
        response.put("paymentStatus", dueAmount.signum() == 0 ? "PAID" : paidAmount.signum() == 0 ? "DUE" : "PARTIAL");
        response.put("paymentMethod", paymentMethod);
        response.put("includeGst", request.getIncludeGst() == null || request.getIncludeGst());
        response.put("createdAt", now);
        return response;
    }

    @Override
    @Transactional
    public Map<String, Object> adjustStock(StockAdjustment request) {
        if (request == null || blank(request.getProductId()) || request.getQuantity() == null
                || request.getQuantity().signum() == 0) {
            throw bad("productId and non-zero quantity are required");
        }

        ErpRecordEntity productRecord = erpRecordRepository.findForUpdate("products", request.getProductId())
                .orElseThrow(() -> bad("Product not found"));
        ObjectNode product = requireObject(productRecord.getPayload());
        BigDecimal current = decimal(product.get("stock"));
        BigDecimal updated = current.add(request.getQuantity());
        if (updated.signum() < 0) throw bad("Stock cannot become negative");

        product.put("stock", updated);
        productRecord.setPayload(product);
        productRecord.setUpdatedAt(OffsetDateTime.now());
        erpRecordRepository.save(productRecord);

        String movement = request.getQuantity().signum() > 0 ? "ADJUSTMENT_IN" : "ADJUSTMENT_OUT";
        stockLedgerRepository.save(StockLedgerEntity.builder()
                .productId(request.getProductId())
                .productName(product.path("name").asText("Product"))
                .movementType(movement)
                .quantity(request.getQuantity())
                .referenceNo(request.getReferenceNo())
                .note(blank(request.getNote()) ? "Manual stock adjustment" : request.getNote())
                .createdAt(OffsetDateTime.now())
                .build());

        return Map.of("success", true, "productId", request.getProductId(),
                "previousStock", current, "newStock", updated);
    }

    private ObjectNode requireObject(JsonNode node) {
        if (node == null || !node.isObject()) throw bad("Product data is invalid");
        return (ObjectNode) node.deepCopy();
    }

    private static BigDecimal decimal(JsonNode node) {
        if (node == null || node.isNull() || node.asText().isBlank()) return BigDecimal.ZERO;
        try { return new BigDecimal(node.asText()); }
        catch (NumberFormatException exception) { throw bad("Invalid numeric product data"); }
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }
    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
