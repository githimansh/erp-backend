package in.yashNayan.Bilingsoftware.controller;

import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import in.yashNayan.Bilingsoftware.service.CustomerSalesService;
import in.yashNayan.Bilingsoftware.dto.request.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/erp/phase4")
@RequiredArgsConstructor
public class CustomerSalesController {
    private final CustomerSalesService service;

    @GetMapping("/returns")
    public List<Map<String,Object>> returns() {
        return service.returns();
    }

    @PostMapping("/returns")
    public Map<String,Object> createReturn(@RequestBody ReturnRequest req) {
        return service.createReturn(req);
    }

    @GetMapping("/customers/{customerId}/ledger")
    public Map<String,Object> customerLedger(@PathVariable String customerId) {
        return service.customerLedger(customerId);
    }

    @PostMapping("/customers/credit")
    public Map<String,Object> addCreditSale(@RequestBody CustomerCreditRequest req) {
        return service.addCreditSale(req);
    }

    @PostMapping("/customers/payment")
    public Map<String,Object> customerPayment(@RequestBody CustomerPaymentRequest req) {
        return service.customerPayment(req);
    }

    @GetMapping("/gst/invoices")
    public List<Map<String,Object>> gstInvoices() {
        return service.gstInvoices();
    }

    @PostMapping("/gst/invoices")
    public Map<String,Object> createGstInvoice(@RequestBody GstRequest req) {
        return service.createGstInvoice(req);
    }

}
