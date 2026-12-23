package in.yashNayan.Bilingsoftware.service.impl;

import in.yashNayan.Bilingsoftware.entity.AccountingPeriodEntity;
import in.yashNayan.Bilingsoftware.entity.AuditEventEntity;
import in.yashNayan.Bilingsoftware.entity.ChartOfAccountEntity;
import in.yashNayan.Bilingsoftware.entity.JournalEntryEntity;
import in.yashNayan.Bilingsoftware.entity.JournalLineEntity;
import in.yashNayan.Bilingsoftware.repository.AccountingPeriodRepository;
import in.yashNayan.Bilingsoftware.repository.AuditEventRepository;
import in.yashNayan.Bilingsoftware.repository.ChartOfAccountRepository;
import in.yashNayan.Bilingsoftware.repository.JournalEntryRepository;
import in.yashNayan.Bilingsoftware.repository.JournalLineRepository;
import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.service.AccountingPostingService.Line;
import com.fasterxml.jackson.databind.ObjectMapper;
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
@Transactional
public class AccountingPostingServiceImpl implements AccountingPostingService {

    private final ChartOfAccountRepository chartOfAccountRepository;
    private final AccountingPeriodRepository accountingPeriodRepository;
    private final JournalEntryRepository journalEntryRepository;
    private final JournalLineRepository journalLineRepository;
    private final AuditEventRepository auditEventRepository;
    private final ObjectMapper objectMapper;

    @Override
    public void ensureAccounts() {
        Map<String, String[]> defaults = new LinkedHashMap<>();
        defaults.put("CASH", new String[]{"Cash in Hand", "ASSET"});
        defaults.put("BANK", new String[]{"Bank Account", "ASSET"});
        defaults.put("OWNER-CAPITAL", new String[]{"Owner Capital", "EQUITY"});
        defaults.put("OPENING-BALANCE", new String[]{"Opening Balance Clearing", "EQUITY"});
        defaults.put("SALES", new String[]{"Sales Revenue", "INCOME"});
        defaults.put("SALES-RETURNS", new String[]{"Sales Returns", "EXPENSE"});
        defaults.put("PURCHASES", new String[]{"Purchases", "EXPENSE"});
        defaults.put("INVENTORY", new String[]{"Inventory Asset", "ASSET"});
        defaults.put("COGS", new String[]{"Cost of Goods Sold", "EXPENSE"});
        defaults.put("INPUT-GST", new String[]{"Input GST Credit", "ASSET"});
        defaults.put("GST-PAYABLE", new String[]{"GST Payable", "LIABILITY"});
        defaults.put("ACCOUNTS-RECEIVABLE", new String[]{"Accounts Receivable", "ASSET"});
        defaults.put("ACCOUNTS-PAYABLE", new String[]{"Accounts Payable", "LIABILITY"});
        OffsetDateTime now = OffsetDateTime.now();
        List<ChartOfAccountEntity> missing = defaults.entrySet().stream()
                .filter(entry -> !chartOfAccountRepository.existsById(entry.getKey()))
                .map(entry -> ChartOfAccountEntity.builder()
                        .accountCode(entry.getKey())
                        .accountName(entry.getValue()[0])
                        .accountType(entry.getValue()[1])
                        .isSystem(true)
                        .createdAt(now)
                        .build())
                .toList();
        if (!missing.isEmpty()) chartOfAccountRepository.saveAll(missing);
    }

    @Override
    public void assertOpenDate(LocalDate date) {
        if (accountingPeriodRepository.existsByStatusAndPeriodStartLessThanEqualAndPeriodEndGreaterThanEqual(
                "CLOSED", date, date)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Accounting period is closed for " + date);
        }
    }

    @Override
    public boolean post(String sourceRef, LocalDate date, String memo, List<Line> lines) {
        if (lines == null || lines.size() < 2) return false;
        ensureAccounts();
        assertOpenDate(date);
        if (journalEntryRepository.existsBySourceReference(sourceRef)) return false;

        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (Line line : lines) {
            if (line.amount().signum() > 0) debit = debit.add(line.amount());
            else credit = credit.add(line.amount().abs());
        }
        debit = debit.setScale(2, RoundingMode.HALF_UP);
        credit = credit.setScale(2, RoundingMode.HALF_UP);
        if (debit.signum() == 0 || debit.compareTo(credit) != 0) {
            throw new IllegalArgumentException("Accounting journal must balance: " + sourceRef);
        }

        String journalNo = "AUTO-" + sourceRef;
        JournalEntryEntity journal = journalEntryRepository.save(JournalEntryEntity.builder()
                .journalNo(journalNo)
                .journalDate(date)
                .memo(memo)
                .totalDebit(debit)
                .totalCredit(credit)
                .sourceReference(sourceRef)
                .createdAt(OffsetDateTime.now())
                .build());

        List<JournalLineEntity> journalLines = lines.stream().map(line -> JournalLineEntity.builder()
                .journalId(journal.getId())
                .accountCode(line.accountCode())
                .debit(line.amount().signum() > 0 ? line.amount() : BigDecimal.ZERO)
                .credit(line.amount().signum() < 0 ? line.amount().abs() : BigDecimal.ZERO)
                .build()).toList();
        journalLineRepository.saveAll(journalLines);
        audit("ACCOUNTING_POST", "JOURNAL", journalNo,
                Map.of("sourceReference", sourceRef, "debit", debit, "credit", credit));
        return true;
    }

    @Override
    public void postSale(String invoiceNo, LocalDate date, BigDecimal subtotal, BigDecimal discount,
                         BigDecimal tax, String method, BigDecimal cost) {
        BigDecimal total = subtotal.subtract(discount).max(BigDecimal.ZERO).add(tax);
        postSale(invoiceNo, date, subtotal, discount, tax, method, cost, total, BigDecimal.ZERO);
    }

    @Override
    public void postSale(String invoiceNo, LocalDate date, BigDecimal subtotal, BigDecimal discount,
                         BigDecimal tax, String method, BigDecimal cost,
                         BigDecimal paidAmount, BigDecimal dueAmount) {
        BigDecimal net = subtotal.subtract(discount).max(BigDecimal.ZERO);
        List<Line> lines = new ArrayList<>();
        if (paidAmount != null && paidAmount.signum() > 0) {
            lines.add(new Line(AccountingPostingService.paymentAccount(method), paidAmount));
        }
        if (dueAmount != null && dueAmount.signum() > 0) {
            lines.add(new Line("ACCOUNTS-RECEIVABLE", dueAmount));
        }
        if (net.signum() > 0) lines.add(new Line("SALES", net.negate()));
        if (tax.signum() > 0) lines.add(new Line("GST-PAYABLE", tax.negate()));
        if (cost != null && cost.signum() > 0) {
            lines.add(new Line("COGS", cost));
            lines.add(new Line("INVENTORY", cost.negate()));
        }
        post("POS-" + invoiceNo, date, "POS sale " + invoiceNo, lines);
    }

    @Override
    public void postPurchase(String purchaseNo, LocalDate date, BigDecimal subtotal, BigDecimal tax, BigDecimal total) {
        List<Line> lines = new ArrayList<>();
        if (subtotal.signum() > 0) lines.add(new Line("INVENTORY", subtotal));
        if (tax.signum() > 0) lines.add(new Line("INPUT-GST", tax));
        lines.add(new Line("ACCOUNTS-PAYABLE", total.negate()));
        post("PURCHASE-" + purchaseNo, date, "Goods received " + purchaseNo, lines);
    }

    @Override
    public void postSupplierPayment(String paymentNo, LocalDate date, BigDecimal amount, String method) {
        post("SUPPLIER-PAYMENT-" + paymentNo, date, "Supplier payment " + paymentNo,
                List.of(new Line("ACCOUNTS-PAYABLE", amount), new Line(AccountingPostingService.paymentAccount(method), amount.negate())));
    }

    @Override
    public void postCustomerCredit(String ref, LocalDate date, BigDecimal amount) {
        post("CUSTOMER-CREDIT-" + ref, date, "Customer credit sale " + ref,
                List.of(new Line("ACCOUNTS-RECEIVABLE", amount), new Line("SALES", amount.negate())));
    }

    @Override
    public void postCustomerPayment(String ref, LocalDate date, BigDecimal amount, String method) {
        post("CUSTOMER-PAYMENT-" + ref, date, "Customer payment " + ref,
                List.of(new Line(AccountingPostingService.paymentAccount(method), amount), new Line("ACCOUNTS-RECEIVABLE", amount.negate())));
    }

    @Override
    public void postSalesReturn(String returnNo, LocalDate date, BigDecimal refund, BigDecimal taxPart,
                                String method, BigDecimal returnedCost, BigDecimal dueApplied) {
        BigDecimal net = refund.subtract(taxPart).max(BigDecimal.ZERO);
        List<Line> lines = new ArrayList<>();
        if (net.signum() > 0) lines.add(new Line("SALES-RETURNS", net));
        if (taxPart.signum() > 0) lines.add(new Line("GST-PAYABLE", taxPart));
        if (dueApplied.signum()>0) lines.add(new Line("ACCOUNTS-RECEIVABLE",dueApplied.negate()));
        BigDecimal payout=refund.subtract(dueApplied);
        if (payout.signum()>0) lines.add(new Line(AccountingPostingService.paymentAccount(method),payout.negate()));
        if (returnedCost != null && returnedCost.signum() > 0) {
            lines.add(new Line("INVENTORY", returnedCost));
            lines.add(new Line("COGS", returnedCost.negate()));
        }
        post("SALES-RETURN-" + returnNo, date, "Sales return " + returnNo, lines);
    }

    @Override
    public void audit(String action, String entity, String ref, Map<String, ?> details) {
        auditEventRepository.save(AuditEventEntity.builder()
                .actionType(action)
                .entityType(entity)
                .entityReference(ref)
                .details(objectMapper.valueToTree(details == null ? Map.of() : details))
                .createdAt(OffsetDateTime.now())
                .build());
    }
}
