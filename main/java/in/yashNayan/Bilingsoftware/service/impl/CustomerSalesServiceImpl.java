package in.yashNayan.Bilingsoftware.service.impl;

import in.yashNayan.Bilingsoftware.dto.request.*;

import in.yashNayan.Bilingsoftware.service.CustomerSalesService;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import org.springframework.http.HttpStatus;
import in.yashNayan.Bilingsoftware.repository.CustomerSalesRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CustomerSalesServiceImpl implements CustomerSalesService {
    private final CustomerSalesRepository jdbc;
    private final ObjectMapper mapper;
    private final AccountingPostingService accounting;

    
    public List<Map<String,Object>> returns() {
        return jdbc.query(CustomerSalesRepository.Query.Q001, (rs,n) -> {
            Map<String,Object> m=new LinkedHashMap<>(); m.put("returnNo",rs.getString("return_no")); m.put("invoiceNo",rs.getString("invoice_no"));
            m.put("customer",rs.getString("customer_name")); m.put("reason",rs.getString("reason")); m.put("refundMethod",rs.getString("refund_method"));
            m.put("refundAmount",rs.getBigDecimal("refund_amount"));
            m.put("dueApplied",rs.getBigDecimal("due_applied"));
            m.put("payout",rs.getBigDecimal("refund_amount").subtract(rs.getBigDecimal("due_applied"))); m.put("status",rs.getString("status"));
            try { m.put("items",mapper.readTree(rs.getString("items_payload"))); } catch(Exception e){throw new IllegalStateException(e);}
            m.put("createdAt",rs.getTimestamp("created_at").toInstant().toString()); return m;
        });
    }

    
    @Transactional
    public Map<String,Object> createReturn(ReturnRequest req) {
        if(req==null||blank(req.invoiceNo)||req.items==null||req.items.isEmpty()) throw bad("Invoice number and at least one return item are required");
        List<String> invoiceRows=jdbc.query(CustomerSalesRepository.Query.Q002,(rs,n)->rs.getString(1)+"\n"+rs.getString(2),req.invoiceNo);
        if(invoiceRows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Original sales invoice not found");
        String[] invoiceParts=invoiceRows.get(0).split("\\n",2); String customer=invoiceParts[0]; JsonNode sold;
        try{sold=mapper.readTree(invoiceParts[1]);}catch(Exception e){throw new IllegalStateException(e);}
        Map<String,JsonNode> soldById=new HashMap<>(); for(JsonNode line:sold) soldById.put(line.path("productId").asText(),line);
        Map<String,Object> totals=jdbc.queryForMap("SELECT subtotal,discount,due_amount-COALESCE((SELECT sum(due_applied) FROM sales_return r WHERE r.invoice_no=p.invoice_no),0) remaining_due FROM pos_invoice p WHERE invoice_no=?",req.invoiceNo);
        BigDecimal subtotal=(BigDecimal)totals.get("subtotal"), discount=(BigDecimal)totals.get("discount");
        Map<String,BigDecimal> discounts=new HashMap<>();
        BigDecimal running=BigDecimal.ZERO, allocated=BigDecimal.ZERO;
        for(JsonNode line:sold){
            running=running.add(num(line.get("unitPrice")).multiply(num(line.get("quantity"))));
            BigDecimal next=subtotal.signum()==0 ? BigDecimal.ZERO : running.multiply(discount).divide(subtotal,2,RoundingMode.HALF_UP);
            discounts.put(line.path("productId").asText(),next.subtract(allocated));
            allocated=next;
        }
        BigDecimal returnedTax=BigDecimal.ZERO;
        String returnNo="RET-"+ LocalDate.now().toString().replace("-","")+"-"+UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
        BigDecimal total=BigDecimal.ZERO, returnedCost=BigDecimal.ZERO; List<Map<String,Object>> lines=new ArrayList<>(); Set<String> returnedProductIds=new HashSet<>();
        for(ReturnItem item:req.items){
            if(item==null||blank(item.productId)||item.quantity==null||item.quantity.stripTrailingZeros().scale()>3||item.quantity.signum()<=0) throw bad("Each return line needs a product and positive quantity");
            if(!returnedProductIds.add(item.productId)) throw bad("Use one line per product in a return request");
            JsonNode original=soldById.get(item.productId); if(original==null) throw bad("Product was not part of this invoice: "+item.productId);
            BigDecimal soldQty=num(original.get("quantity")); BigDecimal prior=jdbc.queryForObject(CustomerSalesRepository.Query.Q003,BigDecimal.class,req.invoiceNo,item.productId);
            if(item.quantity.compareTo(soldQty.subtract(prior))>0) throw bad("Return quantity exceeds remaining sold quantity for "+original.path("productName").asText("product"));
            BigDecimal unitPrice=num(original.get("unitPrice")); BigDecimal taxRate=num(original.get("gstRate"));
            if(item.expectedReturned!=null && prior.compareTo(item.expectedReturned)!=0)
                throw bad("Return history changed. Reopen the invoice.");
            BigDecimal net=num(original.get("lineTotal")).subtract(discounts.get(item.productId));
            BigDecimal amount=portion(net,prior,item.quantity,soldQty);
            BigDecimal refundedTax=portion(num(original.get("taxAmount")),prior,item.quantity,soldQty);
            returnedTax=returnedTax.add(refundedTax);
            total=total.add(amount);
            String name=original.path("productName").asText("Product");
            List<String> productRows=jdbc.query(CustomerSalesRepository.Query.Q004,(rs,n)->rs.getString(1),item.productId);
            if(productRows.isEmpty()) throw bad("Product record not found: "+item.productId);
            BigDecimal itemCost;
            try{ObjectNode p=(ObjectNode)mapper.readTree(productRows.get(0)); BigDecimal stock=num(p.get("stock")); itemCost=num(original.hasNonNull("costPrice")?original.get("costPrice"):p.get("costPrice")); returnedCost=returnedCost.add(itemCost.multiply(item.quantity).setScale(2,RoundingMode.HALF_UP)); p.put("stock",stock.add(item.quantity));
                jdbc.update(CustomerSalesRepository.Query.Q005,mapper.writeValueAsString(p),item.productId);
            }catch(Exception e){throw new IllegalStateException("Could not restock returned product",e);}
            jdbc.update(CustomerSalesRepository.Query.Q006,item.productId,name,"SALES_RETURN",item.quantity,returnNo,"Customer sales return against "+req.invoiceNo);
            Map<String,Object> line=new LinkedHashMap<>(); line.put("productId",item.productId);line.put("productName",name);line.put("quantity",item.quantity);line.put("unitPrice",unitPrice);line.put("gstRate",taxRate);line.put("refundAmount",amount);line.put("taxAmount",refundedTax);line.put("costPrice",itemCost);lines.add(line);
        }
        BigDecimal applied=((BigDecimal)totals.get("remaining_due")).max(BigDecimal.ZERO).min(total);
        BigDecimal payout=total.subtract(applied);
        String method=blank(req.refundMethod)?"CASH":req.refundMethod.trim().toUpperCase(Locale.ROOT);
        if(!Set.of("CASH","UPI","CARD","BANK_TRANSFER","STORE_CREDIT").contains(method)) throw bad("Unsupported refund method");
        if("STORE_CREDIT".equals(method)&&blank(req.customerId)) throw bad("Customer record ID is required when refund method is STORE_CREDIT");
        try{jdbc.update(CustomerSalesRepository.Query.Q007,returnNo,req.invoiceNo,customer,req.reason,method,total,applied,mapper.writeValueAsString(lines));
            for(Map<String,Object> line:lines) jdbc.update(CustomerSalesRepository.Query.Q008,returnNo,req.invoiceNo,line.get("productId"),line.get("productName"),line.get("quantity"),line.get("refundAmount"));
        }catch(Exception e){throw new IllegalStateException("Could not save sales return",e);}
        if(payout.signum()>0&&"STORE_CREDIT".equals(method)&&!blank(req.customerId)){
            Map<String,Object> c=customer(req.customerId); jdbc.update(CustomerSalesRepository.Query.Q009,req.customerId,customerName(c),payout,returnNo,method,"Store credit for returned sale");
        }
        accounting.postSalesReturn(returnNo, LocalDate.now(), total, returnedTax, method, returnedCost, applied);
        return Map.of("success",true,"returnNo",returnNo,"invoiceNo",req.invoiceNo,"refundAmount",total,"dueApplied",applied,"payout",payout,"refundMethod",method,"stockRestored",true,"items",lines);
    }

    
    public Map<String,Object> customerLedger(String customerId){
        Map<String,Object> c=customer(customerId); BigDecimal balance=customerBalance(customerId);
        List<Map<String,Object>> entries=jdbc.query(CustomerSalesRepository.Query.Q010,(rs,n)->{
            Map<String,Object>m=new LinkedHashMap<>();m.put("entryType",rs.getString("entry_type"));m.put("debit",rs.getBigDecimal("debit"));m.put("credit",rs.getBigDecimal("credit"));m.put("referenceNo",rs.getString("reference_no"));m.put("paymentMethod",rs.getString("payment_method"));m.put("note",rs.getString("note"));m.put("createdAt",rs.getTimestamp("created_at").toInstant().toString());return m;},customerId);
        return Map.of("customerId",customerId,"customerName",customerName(c),"balance",balance,"entries",entries);
    }

    
    @Transactional
    public Map<String,Object> addCreditSale(CustomerCreditRequest req){
        if(req==null||blank(req.customerId)||req.amount==null||req.amount.signum()<=0) throw bad("Customer and positive credit amount are required");
        Map<String,Object> c=customer(req.customerId); String name=customerName(c);
        if(req.invoiceNo!=null&&!req.invoiceNo.isBlank()){
            Integer exists=jdbc.queryForObject(CustomerSalesRepository.Query.Q011,Integer.class,req.invoiceNo);
            if(exists==null||exists==0) throw bad("Sales invoice does not exist");
        }
        Long ledgerId=jdbc.queryForObject(CustomerSalesRepository.Query.Q012,Long.class,req.customerId,name,req.amount,req.invoiceNo,blank(req.note)?"Customer credit / Udhar":req.note);
        boolean alreadyPosted=false;
        if(!blank(req.invoiceNo)) { List<String> paymentMethods=jdbc.query(CustomerSalesRepository.Query.Q013,(rs,n)->rs.getString(1),req.invoiceNo); if(!paymentMethods.isEmpty() && "CREDIT".equalsIgnoreCase(paymentMethods.get(0))) { Integer posted=jdbc.queryForObject(CustomerSalesRepository.Query.Q014,Integer.class,"POS-"+req.invoiceNo); alreadyPosted=posted!=null&&posted>0; } }
        if(!alreadyPosted) accounting.postCustomerCredit(ledgerId.toString(), LocalDate.now(), req.amount);
        return Map.of("success",true,"customerId",req.customerId,"amount",req.amount,"outstanding",customerBalance(req.customerId));
    }

    
    @Transactional
    public Map<String,Object> customerPayment(CustomerPaymentRequest req){
        if(req==null||blank(req.customerId)||req.amount==null||req.amount.signum()<=0) throw bad("Customer and positive payment amount are required");
        Map<String,Object> c=customer(req.customerId); BigDecimal before=customerBalance(req.customerId);
        if(req.amount.compareTo(before)>0) throw bad("Payment exceeds outstanding due of "+before);
        String method=blank(req.paymentMethod)?"CASH":req.paymentMethod.trim().toUpperCase(Locale.ROOT);
        Long ledgerId=jdbc.queryForObject(CustomerSalesRepository.Query.Q015,Long.class,req.customerId,customerName(c),req.amount,req.referenceNo,method,blank(req.note)?"Customer payment received":req.note);
        accounting.postCustomerPayment(ledgerId.toString(), LocalDate.now(), req.amount, method);
        return Map.of("success",true,"previousOutstanding",before,"received",req.amount,"outstanding",before.subtract(req.amount));
    }

    
    public List<Map<String,Object>> gstInvoices(){return jdbc.query(CustomerSalesRepository.Query.Q016,(rs,n)->{
        Map<String,Object>m=new LinkedHashMap<>();m.put("invoiceNo",rs.getString("invoice_no"));m.put("sellerGstin",rs.getString("seller_gstin"));m.put("buyerGstin",rs.getString("buyer_gstin"));m.put("placeOfSupply",rs.getString("place_of_supply"));m.put("supplyType",rs.getString("supply_type"));m.put("taxableValue",rs.getBigDecimal("taxable_value"));m.put("cgst",rs.getBigDecimal("cgst"));m.put("sgst",rs.getBigDecimal("sgst"));m.put("igst",rs.getBigDecimal("igst"));m.put("totalTax",rs.getBigDecimal("total_tax"));m.put("invoiceTotal",rs.getBigDecimal("invoice_total"));m.put("createdAt",rs.getTimestamp("created_at").toInstant().toString());return m;});}

    
    @Transactional
    public Map<String,Object> createGstInvoice(GstRequest req){
        if(req==null||blank(req.invoiceNo)) throw bad("Original POS invoice number is required");
        String supply=blank(req.supplyType)?"INTRA":req.supplyType.trim().toUpperCase(Locale.ROOT); if(!Set.of("INTRA","INTER").contains(supply)) throw bad("supplyType must be INTRA or INTER");
        List<String> rows=jdbc.query(CustomerSalesRepository.Query.Q017,(rs,n)->rs.getString(1)+"\n"+rs.getBigDecimal(2)+"\n"+rs.getBigDecimal(3)+"\n"+rs.getBigDecimal(4),req.invoiceNo);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"POS invoice not found");
        String[] p=rows.get(0).split("\\n",4); JsonNode items; try{items=mapper.readTree(p[0]);}catch(Exception e){throw new IllegalStateException(e);}
        BigDecimal grossTaxable=BigDecimal.ZERO,cgst=BigDecimal.ZERO,sgst=BigDecimal.ZERO,igst=BigDecimal.ZERO; List<Map<String,Object>> lines=new ArrayList<>();
        for(JsonNode item:items){BigDecimal qty=num(item.get("quantity")),price=num(item.get("unitPrice")),rate=num(item.get("gstRate"));BigDecimal base=price.multiply(qty).setScale(2,RoundingMode.HALF_UP);BigDecimal tax=num(item.get("taxAmount"));
            if(tax.signum()==0&&rate.signum()>0) tax=base.multiply(rate).divide(new BigDecimal("100"),2,RoundingMode.HALF_UP);
            grossTaxable=grossTaxable.add(base); if("INTER".equals(supply)) igst=igst.add(tax); else {BigDecimal half=tax.divide(new BigDecimal("2"),2,RoundingMode.HALF_UP);cgst=cgst.add(half);sgst=sgst.add(tax.subtract(half));}
            Map<String,Object> l=new LinkedHashMap<>();l.put("productId",item.path("productId").asText());l.put("description",item.path("productName").asText("Product"));l.put("quantity",qty);l.put("unitPrice",price);l.put("grossValue",base);l.put("gstRate",rate);l.put("taxAmount",tax);lines.add(l);
        }
        BigDecimal discount=new BigDecimal(p[2]); BigDecimal taxable=grossTaxable.subtract(discount); if(taxable.signum()<0) throw bad("Invoice discount exceeds taxable value");
        BigDecimal remainingDiscount=discount; for(int i=0;i<lines.size();i++){Map<String,Object> line=lines.get(i);BigDecimal gross=(BigDecimal)line.get("grossValue");BigDecimal share=(i==lines.size()-1)?remainingDiscount:(grossTaxable.signum()==0?BigDecimal.ZERO:discount.multiply(gross).divide(grossTaxable,2,RoundingMode.HALF_UP));remainingDiscount=remainingDiscount.subtract(share);line.put("taxableValue",gross.subtract(share));line.remove("grossValue");}
        BigDecimal tax=cgst.add(sgst).add(igst), invoiceTotal=taxable.add(tax);
        Map<String,Object> payload=new LinkedHashMap<>();payload.put("invoiceNo",req.invoiceNo);payload.put("sellerGstin",req.sellerGstin);payload.put("buyerGstin",req.buyerGstin);payload.put("placeOfSupply",req.placeOfSupply);payload.put("supplyType",supply);payload.put("taxableValue",taxable);payload.put("discount",discount);payload.put("cgst",cgst);payload.put("sgst",sgst);payload.put("igst",igst);payload.put("totalTax",tax);payload.put("invoiceTotal",invoiceTotal);payload.put("items",lines);
        try{jdbc.update(CustomerSalesRepository.Query.Q018,req.invoiceNo,req.sellerGstin,req.buyerGstin,req.placeOfSupply,supply,taxable,cgst,sgst,igst,tax,invoiceTotal,mapper.writeValueAsString(payload));}catch(Exception e){throw new IllegalStateException("Could not save GST invoice",e);}
        return Map.of("success",true,"invoice",payload);
    }

    private Map<String,Object> customer(String id){List<Map<String,Object>> r=jdbc.query(CustomerSalesRepository.Query.Q019,(rs,n)->{try{return mapper.readValue(rs.getString(1),Map.class);}catch(Exception e){throw new IllegalStateException(e);}},id);if(r.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Customer not found: "+id);return r.get(0);}
    private String customerName(Map<String,Object> c){Object n=c.get("name");if(n==null||n.toString().isBlank())throw bad("Customer record must contain a name");return n.toString();}
    private BigDecimal customerBalance(String id){BigDecimal b=jdbc.queryForObject(CustomerSalesRepository.Query.Q020,BigDecimal.class,id);return b==null?BigDecimal.ZERO:b;}
    private static BigDecimal num(JsonNode n){if(n==null||n.isNull()||n.asText().isBlank())return BigDecimal.ZERO;try{return new BigDecimal(n.asText());}catch(Exception e){throw bad("Invalid numeric value");}}
    private static boolean blank(String s){return s==null||s.isBlank();}
    private static ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    
    
    
    
    

    static BigDecimal portion(BigDecimal amount, BigDecimal prior, BigDecimal quantity, BigDecimal sold) {
        return amount.multiply(prior.add(quantity)).divide(sold,2,RoundingMode.HALF_UP)
                .subtract(amount.multiply(prior).divide(sold,2,RoundingMode.HALF_UP));
    }
}
