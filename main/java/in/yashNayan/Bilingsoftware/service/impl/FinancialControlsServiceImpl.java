package in.yashNayan.Bilingsoftware.service.impl;

import in.yashNayan.Bilingsoftware.dto.request.*;

import in.yashNayan.Bilingsoftware.service.FinancialControlsService;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import org.springframework.http.HttpStatus;
import in.yashNayan.Bilingsoftware.repository.FinancialControlsRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class FinancialControlsServiceImpl implements FinancialControlsService {
    private final FinancialControlsRepository jdbc;
    private final ObjectMapper mapper;
    private final AccountingPostingService accounting;

    
    public Map<String,Object> status(){
        accounting.ensureAccounts();
        Integer journals=jdbc.queryForObject(FinancialControlsRepository.Query.Q001,Integer.class);
        Integer pending=jdbc.queryForObject(FinancialControlsRepository.Query.Q002,Integer.class);
        Integer closed=jdbc.queryForObject(FinancialControlsRepository.Query.Q003,Integer.class);
        return Map.of("journalCount",journals==null?0:journals,"unmatchedBankLines",pending==null?0:pending,"closedPeriods",closed==null?0:closed,
                "modules",List.of("automatic-posting","opening-balances","bank-reconciliation","inventory-valuation","period-close","audit-trail"));
    }

    
    @Transactional
    public Map<String,Object> backfill(){
        accounting.ensureAccounts(); int posted=0, skipped=0;
        List<Map<String,Object>> sales=jdbc.query(FinancialControlsRepository.Query.Q004,(rs,n)->row(rs.getString(1),rs.getDate(2).toLocalDate(),rs.getBigDecimal(3),rs.getBigDecimal(4),rs.getBigDecimal(5),rs.getString(6)));
        for(Map<String,Object> r:sales){String ref="POS-"+r.get("ref"); if(exists(ref)){skipped++;continue;} accounting.postSale((String)r.get("ref"),(LocalDate)r.get("date"),(BigDecimal)r.get("a"),(BigDecimal)r.get("b"),(BigDecimal)r.get("c"),(String)r.get("method"),BigDecimal.ZERO);posted++;}
        List<Map<String,Object>> purchases=jdbc.query(FinancialControlsRepository.Query.Q005,(rs,n)->rowPurchase(rs.getString(1),rs.getDate(2).toLocalDate(),rs.getBigDecimal(3),rs.getBigDecimal(4),rs.getBigDecimal(5)));
        for(Map<String,Object> r:purchases){String ref="PURCHASE-"+r.get("ref");if(exists(ref)){skipped++;continue;} accounting.postPurchase((String)r.get("ref"),(LocalDate)r.get("date"),(BigDecimal)r.get("a"),(BigDecimal)r.get("b"),(BigDecimal)r.get("c"));posted++;}
        List<Map<String,Object>> supplierPays=jdbc.query(FinancialControlsRepository.Query.Q006,(rs,n)->Map.of("ref",rs.getString(1),"date",rs.getDate(2).toLocalDate(),"amount",rs.getBigDecimal(3),"method",rs.getString(4)));
        for(Map<String,Object> r:supplierPays){String ref="SUPPLIER-PAYMENT-"+r.get("ref");if(exists(ref)){skipped++;continue;}accounting.postSupplierPayment((String)r.get("ref"),(LocalDate)r.get("date"),(BigDecimal)r.get("amount"),(String)r.get("method"));posted++;}
        List<Map<String,Object>> cust=jdbc.query(FinancialControlsRepository.Query.Q007,(rs,n)->{Map<String,Object>m=new LinkedHashMap<>();m.put("id",rs.getLong(1));m.put("type",rs.getString(2));m.put("date",rs.getDate(3).toLocalDate());m.put("ref",rs.getString(4));m.put("debit",rs.getBigDecimal(5));m.put("credit",rs.getBigDecimal(6));m.put("method",rs.getString(7));return m;});
        for(Map<String,Object> r:cust){String type=(String)r.get("type");String ref="CUSTOMER-"+type+"-"+r.get("id");if(exists(ref)){skipped++;continue;}if("SALES_RETURN_CREDIT".equals(type)||!("PAYMENT".equals(type)||"CREDIT_SALE".equals(type))){skipped++;continue;}if("CREDIT_SALE".equals(type)&&r.get("ref")!=null&&exists("POS-"+r.get("ref"))){skipped++;continue;}BigDecimal amount="PAYMENT".equals(type)?(BigDecimal)r.get("credit"):(BigDecimal)r.get("debit");if(amount==null||amount.signum()==0){skipped++;continue;}if("PAYMENT".equals(type))accounting.postCustomerPayment(r.get("id").toString(),(LocalDate)r.get("date"),amount,(String)r.get("method"));else accounting.postCustomerCredit(r.get("id").toString(),(LocalDate)r.get("date"),amount);posted++;}
        List<Map<String,Object>> returns=jdbc.query(FinancialControlsRepository.Query.Q008,(rs,n)->{Map<String,Object>m=new LinkedHashMap<>();m.put("ref",rs.getString(1));m.put("date",rs.getDate(2).toLocalDate());m.put("amount",rs.getBigDecimal(3));m.put("method",rs.getString(4));m.put("tax",rs.getBigDecimal(5));m.put("cost",rs.getBigDecimal(6));m.put("applied",rs.getBigDecimal(7));return m;});
        for(Map<String,Object> r:returns){String ref="SALES-RETURN-"+r.get("ref");if(exists(ref)){skipped++;continue;}accounting.postSalesReturn((String)r.get("ref"),(LocalDate)r.get("date"),(BigDecimal)r.get("amount"),(BigDecimal)r.get("tax"),(String)r.get("method"),(BigDecimal)r.get("cost"),(BigDecimal)r.get("applied"));posted++;}
        accounting.audit("BACKFILL", "ACCOUNTING", "PHASE6-BACKFILL", Map.of("posted",posted,"skipped",skipped));
        return Map.of("success",true,"posted",posted,"skippedAlreadyPostedOrZero",skipped,"message","Backfill is idempotent by source reference. Review opening balances and bank reconciliation before relying on reports.");
    }

    
    public List<Map<String,Object>> openingBalances(){return jdbc.query(FinancialControlsRepository.Query.Q009,(rs,n)->{Map<String,Object>m=new LinkedHashMap<>();m.put("journalNo",rs.getString(1));m.put("date",rs.getDate(2).toLocalDate().toString());m.put("memo",rs.getString(3));m.put("accountCode",rs.getString(4));m.put("accountName",rs.getString(5));m.put("debit",rs.getBigDecimal(6));m.put("credit",rs.getBigDecimal(7));return m;});}

    
    @Transactional
    public Map<String,Object> openingBalances(OpeningRequest req){
        if(req==null||req.lines==null||req.lines.size()<2)throw bad("At least two opening balance lines are required");
        LocalDate date=req.date==null?LocalDate.now():req.date; accounting.ensureAccounts(); accounting.assertOpenDate(date);
        BigDecimal debit=BigDecimal.ZERO,credit=BigDecimal.ZERO;Set<String> seen=new HashSet<>();
        for(OpeningLine l:req.lines){if(l==null||blank(l.accountCode)||l.amount==null||l.amount.signum()==0)throw bad("Each opening line needs accountCode and non-zero signed amount");String code=l.accountCode.trim().toUpperCase(Locale.ROOT);if(!seen.add(code))throw bad("Duplicate account in opening balances: "+code);Integer n=jdbc.queryForObject(FinancialControlsRepository.Query.Q010,Integer.class,code);if(n==null||n==0)throw bad("Unknown account: "+code);if(l.amount.signum()>0)debit=debit.add(l.amount);else credit=credit.add(l.amount.abs());}
        debit=debit.setScale(2,RoundingMode.HALF_UP);credit=credit.setScale(2,RoundingMode.HALF_UP);if(debit.signum()==0||debit.compareTo(credit)!=0)throw bad("Opening balances must balance. Positive amount = debit; negative amount = credit.");
        String ref="OPENING-"+date;String no="OB-"+date.toString().replace("-","");if(exists(ref))throw new ResponseStatusException(HttpStatus.CONFLICT,"Opening balances already posted for this date");
        Long id=jdbc.queryForObject(FinancialControlsRepository.Query.Q011,Long.class,no,date,blank(req.memo)?"Opening balances":req.memo,debit,credit,ref);
        for(OpeningLine l:req.lines)jdbc.update(FinancialControlsRepository.Query.Q012,id,l.accountCode.trim().toUpperCase(Locale.ROOT),l.amount.signum()>0?l.amount:BigDecimal.ZERO,l.amount.signum()<0?l.amount.abs():BigDecimal.ZERO);
        accounting.audit("OPENING_BALANCE_POST", "JOURNAL", no, Map.of("date",date.toString(),"debit",debit,"credit",credit));return Map.of("success",true,"journalNo",no,"debit",debit,"credit",credit);
    }

    
    public Map<String,Object> bankStatement(){List<Map<String,Object>> rows=jdbc.query(FinancialControlsRepository.Query.Q013,(rs,n)->{Map<String,Object>m=new LinkedHashMap<>();m.put("id",rs.getLong(1));m.put("date",rs.getDate(2).toLocalDate().toString());m.put("description",rs.getString(3));m.put("referenceNo",rs.getString(4));m.put("amount",rs.getBigDecimal(5));m.put("status",rs.getString(6));m.put("journalId",(Long)rs.getObject(7));return m;});Integer matched=jdbc.queryForObject(FinancialControlsRepository.Query.Q014,Integer.class);return Map.of("lines",rows,"matched",matched==null?0:matched,"unmatched",rows.size()-(matched==null?0:matched));}

    
    @Transactional
    public Map<String,Object> importStatement(BankImportRequest req){if(req==null||req.lines==null||req.lines.isEmpty())throw bad("Provide at least one bank statement line");int imported=0,duplicates=0,matched=0;
        for(BankLine line:req.lines){if(line.date==null||line.amount==null||line.amount.signum()==0)throw bad("Each bank line requires date and non-zero amount");String account=blank(line.accountCode)?"BANK":line.accountCode.trim().toUpperCase(Locale.ROOT);if(!"BANK".equals(account))throw bad("Only BANK account is configured for reconciliation in this phase");
            int n=jdbc.update(FinancialControlsRepository.Query.Q015,account,line.date,line.description,line.referenceNo,line.amount.setScale(2,RoundingMode.HALF_UP));if(n==0){duplicates++;continue;}imported++;
            Long id=jdbc.queryForObject(FinancialControlsRepository.Query.Q016,Long.class,account,line.date,line.referenceNo,line.amount.setScale(2,RoundingMode.HALF_UP));if(autoMatch(id,line.date,line.amount))matched++;
        }
        accounting.audit("BANK_STATEMENT_IMPORT","BANK_STATEMENT","IMPORT-"+UUID.randomUUID(),Map.of("imported",imported,"duplicates",duplicates,"autoMatched",matched));return Map.of("success",true,"imported",imported,"duplicates",duplicates,"autoMatched",matched,"unmatched",imported-matched);
    }

    
    @Transactional
    public Map<String,Object> matchBankLine(long id,MatchRequest req){if(req==null||req.journalId==null)throw bad("journalId is required");Map<String,Object> line=jdbc.queryForMap(FinancialControlsRepository.Query.Q017,id);if("MATCHED".equals(line.get("match_status")))throw bad("Bank statement line is already matched");BigDecimal bankAmount=(BigDecimal)line.get("amount");LocalDate date=((Date)line.get("statement_date")).toLocalDate();BigDecimal ledger=jdbc.queryForObject(FinancialControlsRepository.Query.Q018,BigDecimal.class,req.journalId);LocalDate journalDate=jdbc.queryForObject(FinancialControlsRepository.Query.Q019,LocalDate.class,req.journalId);if(ledger==null||ledger.compareTo(bankAmount)!=0||journalDate==null||Math.abs(java.time.temporal.ChronoUnit.DAYS.between(date,journalDate))>7)throw bad("Selected journal does not match amount or date (within 7 days)");jdbc.update(FinancialControlsRepository.Query.Q020,req.journalId,id);accounting.audit("BANK_LINE_MATCH","BANK_STATEMENT",String.valueOf(id),Map.of("journalId",req.journalId));return Map.of("success",true,"statementLineId",id,"journalId",req.journalId);}

    
    public Map<String,Object> inventoryValuation(){List<Map<String,Object>> rows=jdbc.query(FinancialControlsRepository.Query.Q021,(rs,n)->{BigDecimal qty=rs.getBigDecimal("stock"),cost=rs.getBigDecimal("cost"),value=qty.multiply(cost).setScale(2,RoundingMode.HALF_UP);Map<String,Object>m=new LinkedHashMap<>();m.put("productId",rs.getString("record_key"));m.put("productName",rs.getString("name"));m.put("quantity",qty);m.put("unitCost",cost);m.put("valuation",value);return m;});BigDecimal total=rows.stream().map(r->(BigDecimal)r.get("valuation")).reduce(BigDecimal.ZERO,BigDecimal::add);return Map.of("method","Current product costPrice × on-hand quantity (indicative)","totalValuation",total,"products",rows,"disclaimer","This is an indicative valuation, not FIFO or a perpetual weighted-average cost ledger. Verify product cost data before financial reporting.");}

    
    public List<Map<String,Object>> audit(String entityType){String sql="SELECT id,action_type,entity_type,entity_reference,details::text,created_at FROM audit_event"+(blank(entityType)?"":" WHERE entity_type=?")+" ORDER BY created_at DESC,id DESC LIMIT 500";return blank(entityType)?jdbc.query(sql,(rs,n)->auditRow(rs)):jdbc.query(sql,(rs,n)->auditRow(rs),entityType.trim().toUpperCase(Locale.ROOT));}

    
    public List<Map<String,Object>> periods(){return jdbc.query(FinancialControlsRepository.Query.Q022,(rs,n)->{Map<String,Object>m=new LinkedHashMap<>();m.put("id",rs.getLong(1));m.put("name",rs.getString(2));m.put("start",rs.getDate(3).toLocalDate().toString());m.put("end",rs.getDate(4).toLocalDate().toString());m.put("status",rs.getString(5));m.put("closedBy",rs.getString(6));m.put("closedAt",rs.getTimestamp(7)==null?null:rs.getTimestamp(7).toInstant().toString());return m;});}

    
    @Transactional
    public Map<String,Object> closePeriod(PeriodRequest req){if(req==null||req.start==null||req.end==null||req.end.isBefore(req.start))throw bad("Valid period start and end dates are required");Integer overlap=jdbc.queryForObject(FinancialControlsRepository.Query.Q023,Integer.class,req.start,req.end);if(overlap!=null&&overlap>0)throw bad("This period overlaps an already closed period");Integer journalCount=jdbc.queryForObject(FinancialControlsRepository.Query.Q024,Integer.class,req.start,req.end);String name=blank(req.name)?req.start+" to "+req.end:req.name.trim();Long id=jdbc.queryForObject(FinancialControlsRepository.Query.Q025,Long.class,name,req.start,req.end,blank(req.closedBy)?"SYSTEM":req.closedBy);accounting.audit("ACCOUNTING_PERIOD_CLOSE","ACCOUNTING_PERIOD",String.valueOf(id),Map.of("name",name,"start",req.start.toString(),"end",req.end.toString(),"journals",journalCount==null?0:journalCount));return Map.of("success",true,"periodId",id,"name",name,"status","CLOSED","journalsIncluded",journalCount==null?0:journalCount,"note","Future journal postings dated in this period are blocked. This does not generate year-end closing entries.");}

    private boolean autoMatch(long id,LocalDate date,BigDecimal amount){List<Long> candidates=jdbc.query(FinancialControlsRepository.Query.Q026,(rs,n)->rs.getLong(1),date.minusDays(3),date.plusDays(3),amount,date);if(candidates.size()==1){jdbc.update(FinancialControlsRepository.Query.Q020,candidates.get(0),id);return true;}return false;}
    private boolean exists(String ref){Integer n=jdbc.queryForObject(FinancialControlsRepository.Query.Q027,Integer.class,ref);return n!=null&&n>0;}
    private static Map<String,Object> row(String ref,LocalDate date,BigDecimal a,BigDecimal b,BigDecimal c,String method){Map<String,Object>m=new HashMap<>();m.put("ref",ref);m.put("date",date);m.put("a",a);m.put("b",b);m.put("c",c);m.put("method",method);return m;}
    private static Map<String,Object> rowPurchase(String ref,LocalDate date,BigDecimal a,BigDecimal b,BigDecimal c){return row(ref,date,a,b,c,null);}
    private static Map<String,Object> auditRow(java.sql.ResultSet rs)throws java.sql.SQLException{Map<String,Object>m=new LinkedHashMap<>();m.put("id",rs.getLong(1));m.put("action",rs.getString(2));m.put("entityType",rs.getString(3));m.put("reference",rs.getString(4));try{m.put("details",new ObjectMapper().readTree(rs.getString(5)));}catch(Exception e){m.put("details",rs.getString(5));}m.put("createdAt",rs.getTimestamp(6).toInstant().toString());return m;}
    private static boolean blank(String s){return s==null||s.isBlank();}
    private static ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    
    
    
    
    
    
}
