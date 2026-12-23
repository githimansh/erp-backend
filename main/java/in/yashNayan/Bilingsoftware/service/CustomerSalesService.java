package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.dto.request.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public interface CustomerSalesService {
    List<Map<String,Object>> returns();
    Map<String,Object> createReturn(ReturnRequest req);
    Map<String,Object> customerLedger(String customerId);
    Map<String,Object> addCreditSale(CustomerCreditRequest req);
    Map<String,Object> customerPayment(CustomerPaymentRequest req);
    List<Map<String,Object>> gstInvoices();
    Map<String,Object> createGstInvoice(GstRequest req);
}
