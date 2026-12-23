package in.yashNayan.Bilingsoftware.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface AccountingPostingService {
    void ensureAccounts();
    void assertOpenDate(LocalDate date);
    boolean post(String sourceRef, LocalDate date, String memo, List<Line> lines);
    void postSale(String invoiceNo, LocalDate date, BigDecimal subtotal, BigDecimal discount, BigDecimal tax, String method, BigDecimal cost);
    void postSale(String invoiceNo, LocalDate date, BigDecimal subtotal, BigDecimal discount, BigDecimal tax, String method, BigDecimal cost, BigDecimal paidAmount, BigDecimal dueAmount);
    void postPurchase(String purchaseNo, LocalDate date, BigDecimal subtotal, BigDecimal tax, BigDecimal total);
    void postSupplierPayment(String paymentNo, LocalDate date, BigDecimal amount, String method);
    void postCustomerCredit(String ref, LocalDate date, BigDecimal amount);
    void postCustomerPayment(String ref, LocalDate date, BigDecimal amount, String method);
    void postSalesReturn(String returnNo, LocalDate date, BigDecimal refund, BigDecimal taxPart, String method, BigDecimal returnedCost, BigDecimal dueApplied);
    void audit(String action, String entity, String ref, Map<String, ?> details);
    static String paymentAccount(String method) {
        String value = method == null ? "CASH" : method.trim().toUpperCase(java.util.Locale.ROOT);
        return java.util.Set.of("UPI", "CARD", "BANK", "BANK_TRANSFER", "RAZORPAY").contains(value)
                ? "BANK" : (("CREDIT".equals(value) || "STORE_CREDIT".equals(value)) ? "ACCOUNTS-RECEIVABLE" : "CASH");
    }
    record Line(String accountCode, BigDecimal amount) {}
}
