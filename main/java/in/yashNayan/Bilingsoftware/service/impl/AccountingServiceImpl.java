package in.yashNayan.Bilingsoftware.service.impl;

import in.yashNayan.Bilingsoftware.dto.request.*;

import in.yashNayan.Bilingsoftware.service.AccountingService;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import in.yashNayan.Bilingsoftware.service.AccountingPostingService;
import org.springframework.http.HttpStatus;
import in.yashNayan.Bilingsoftware.repository.AccountingRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AccountingServiceImpl implements AccountingService {
    private final AccountingRepository jdbc;
    private final ObjectMapper mapper;
    private final AccountingPostingService accounting;

    private static final Set<String> ACCOUNT_TYPES = Set.of("ASSET","LIABILITY","EQUITY","INCOME","EXPENSE");

    
    public List<Map<String,Object>> expenses(String from,
                                             String to) {
        String sql = "SELECT id,expense_no,expense_date,category,description,amount,payment_method,reference_no,created_at FROM expense_entry WHERE (CAST(? AS date) IS NULL OR expense_date>=CAST(? AS date)) AND (CAST(? AS date) IS NULL OR expense_date<=CAST(? AS date)) ORDER BY expense_date DESC,id DESC";
        return jdbc.query(sql,(rs,n)->{
            Map<String,Object> m=new LinkedHashMap<>(); m.put("id",rs.getLong("id")); m.put("expenseNo",rs.getString("expense_no"));
            m.put("date",rs.getDate("expense_date").toLocalDate().toString()); m.put("category",rs.getString("category"));
            m.put("description",rs.getString("description")); m.put("amount",rs.getBigDecimal("amount"));
            m.put("paymentMethod",rs.getString("payment_method")); m.put("referenceNo",rs.getString("reference_no"));
            m.put("createdAt",rs.getTimestamp("created_at").toInstant().toString()); return m;
        },from,from,to,to);
    }

    
    @Transactional
    public Map<String,Object> createExpense(ExpenseRequest req) {
        if(req==null || blank(req.category) || req.amount==null || req.amount.signum()<=0) throw bad("Category and positive amount are required");
        LocalDate date=req.date==null?LocalDate.now():req.date;
        accounting.assertOpenDate(date);
        String method=norm(req.paymentMethod,"CASH");
        if(!Set.of("CASH","UPI","CARD","BANK_TRANSFER").contains(method)) throw bad("Unsupported expense payment method");
        String expenseNo="EXP-"+date.toString().replace("-","")+"-"+UUID.randomUUID().toString().substring(0,8).toUpperCase(Locale.ROOT);
        Long id=jdbc.queryForObject(AccountingRepository.Query.Q001,
                Long.class,expenseNo,date,req.category.trim(),req.description,req.amount.setScale(2,RoundingMode.HALF_UP),method,req.referenceNo);
        String expenseAccount=ensureAccount("EXP-"+slug(req.category),"Expense - "+req.category,"EXPENSE");
        String cashAccount=paymentAccount(method);
        postJournal("EXPENSE-"+expenseNo,date,"Expense "+req.category+" · "+expenseNo,
                List.of(new JournalLine(expenseAccount,req.amount),new JournalLine(cashAccount,req.amount.negate())));
        return Map.of("success",true,"id",id,"expenseNo",expenseNo,"amount",req.amount);
    }

    
    public List<Map<String,Object>> accounts() {
        seedAccounts();
        return jdbc.query(AccountingRepository.Query.Q002,(rs,n)->{
            Map<String,Object> m=new LinkedHashMap<>();m.put("code",rs.getString("account_code"));m.put("name",rs.getString("account_name"));
            m.put("type",rs.getString("account_type"));m.put("system",rs.getBoolean("is_system"));m.put("createdAt",rs.getTimestamp("created_at").toInstant().toString());return m;
        });
    }

    
    public Map<String,Object> createAccount(AccountRequest req) {
        if(req==null||blank(req.code)||blank(req.name)||blank(req.type)) throw bad("Account code, name and type are required");
        String type=req.type.trim().toUpperCase(Locale.ROOT); if(!ACCOUNT_TYPES.contains(type)) throw bad("Account type must be ASSET, LIABILITY, EQUITY, INCOME or EXPENSE");
        jdbc.update(AccountingRepository.Query.Q003,
                req.code.trim().toUpperCase(Locale.ROOT),req.name.trim(),type);
        return Map.of("success",true,"code",req.code.trim().toUpperCase(Locale.ROOT));
    }

    
    public List<Map<String,Object>> journals(String from,String to) {
        return jdbc.query(AccountingRepository.Query.Q004,
                (rs,n)->{Map<String,Object>m=new LinkedHashMap<>();m.put("id",rs.getLong("id"));m.put("journalNo",rs.getString("journal_no"));m.put("date",rs.getDate("journal_date").toLocalDate().toString());m.put("memo",rs.getString("memo"));m.put("debit",rs.getBigDecimal("total_debit"));m.put("credit",rs.getBigDecimal("total_credit"));m.put("createdAt",rs.getTimestamp("created_at").toInstant().toString());return m;},from,from,to,to);
    }

    
    @Transactional
    public Map<String,Object> createJournal(JournalRequest req) {
        if(req==null||req.lines==null||req.lines.size()<2) throw bad("A journal needs at least two lines");
        LocalDate date=req.date==null?LocalDate.now():req.date; accounting.assertOpenDate(date); BigDecimal debit=BigDecimal.ZERO,credit=BigDecimal.ZERO;
        Set<String> seen=new HashSet<>();
        for(JournalLine line:req.lines){
            if(line==null||blank(line.accountCode)||line.amount==null||line.amount.compareTo(BigDecimal.ZERO)==0) throw bad("Each journal line needs an account and non-zero signed amount");
            if(!seen.add(line.accountCode.trim().toUpperCase(Locale.ROOT))) throw bad("Use one line per account in a journal");
            if(!accountExists(line.accountCode)) throw bad("Unknown account: "+line.accountCode);
            if(line.amount.signum()>0) debit=debit.add(line.amount); else credit=credit.add(line.amount.abs());
        }
        debit=debit.setScale(2,RoundingMode.HALF_UP); credit=credit.setScale(2,RoundingMode.HALF_UP);
        if(debit.compareTo(credit)!=0 || debit.signum()<=0) throw bad("Journal is not balanced: total debits must equal total credits");
        String journalNo="JV-"+date.toString().replace("-","")+"-"+UUID.randomUUID().toString().substring(0,8).toUpperCase(Locale.ROOT);
        Long id=jdbc.queryForObject(AccountingRepository.Query.Q005,Long.class,journalNo,date,req.memo,debit,credit);
        for(JournalLine line:req.lines) jdbc.update(AccountingRepository.Query.Q006,id,line.accountCode.trim().toUpperCase(Locale.ROOT),line.amount.signum()>0?line.amount:BigDecimal.ZERO,line.amount.signum()<0?line.amount.abs():BigDecimal.ZERO);
        return Map.of("success",true,"journalNo",journalNo,"debit",debit,"credit",credit);
    }

    
    public Map<String,Object> profitLoss(String from,String to) {
        seedAccounts();
        LocalDate start=parseDate(from,LocalDate.now().withDayOfYear(1)), end=parseDate(to,LocalDate.now());
        List<Map<String,Object>> rows=accountBalances("INCOME,EXPENSE",start,end,null);
        BigDecimal income=BigDecimal.ZERO,expense=BigDecimal.ZERO;
        for(Map<String,Object> row:rows){BigDecimal v=(BigDecimal)row.get("balance");if("INCOME".equals(row.get("type")))income=income.add(v);else expense=expense.add(v);}
        return Map.of("from",start.toString(),"to",end.toString(),"income",income,"expenses",expense,"netProfit",income.subtract(expense),"accounts",rows);
    }

    
    public Map<String,Object> balanceSheet(String asOf) {
        seedAccounts();
        LocalDate date=parseDate(asOf,LocalDate.now());
        List<Map<String,Object>> rows=accountBalances("ASSET,LIABILITY,EQUITY",null,null,date);
        BigDecimal assets=BigDecimal.ZERO,liabilities=BigDecimal.ZERO,equity=BigDecimal.ZERO;
        for(Map<String,Object> row:rows){BigDecimal v=(BigDecimal)row.get("balance");switch((String)row.get("type")){case "ASSET"->assets=assets.add(v);case "LIABILITY"->liabilities=liabilities.add(v);case "EQUITY"->equity=equity.add(v);}}
        return Map.of("asOf",date.toString(),"assets",assets,"liabilities",liabilities,"equity",equity,"liabilitiesAndEquity",liabilities.add(equity),"difference",assets.subtract(liabilities).subtract(equity),"accounts",rows);
    }

    
    public Map<String,Object> cashFlow(String from,String to) {
        seedAccounts();
        LocalDate start=parseDate(from,LocalDate.now().withDayOfYear(1)),end=parseDate(to,LocalDate.now());
        List<Map<String,Object>> rows=jdbc.query(AccountingRepository.Query.Q007,
                (rs,n)->Map.of("code",rs.getString(1),"name",rs.getString(2),"movement",rs.getBigDecimal(3)),start,end);
        BigDecimal net=rows.stream().map(r->(BigDecimal)r.get("movement")).reduce(BigDecimal.ZERO,BigDecimal::add);
        return Map.of("from",start.toString(),"to",end.toString(),"cashAndBankMovement",net,"accounts",rows);
    }

    
    public List<Map<String,Object>> hsnRates() {
        return jdbc.query(AccountingRepository.Query.Q008,(rs,n)->Map.of("hsnSac",rs.getString(1),"description",rs.getString(2),"gstRate",rs.getBigDecimal(3),"active",rs.getBoolean(4)));
    }

    
    public Map<String,Object> saveHsnRate(HsnRequest req) {
        if(req==null||blank(req.hsnSac)||req.gstRate==null||req.gstRate.signum()<0||req.gstRate.compareTo(new BigDecimal("100"))>0) throw bad("Valid HSN/SAC and GST rate from 0 to 100 are required");
        jdbc.update(AccountingRepository.Query.Q009,
                req.hsnSac.trim(),req.description==null?"":req.description.trim(),req.gstRate,req.active==null||req.active);
        return Map.of("success",true,"hsnSac",req.hsnSac,"gstRate",req.gstRate);
    }

    
    public Map<String,Object> gstSummary(String from,String to) {
        LocalDate start=parseDate(from,LocalDate.now().withDayOfMonth(1)),end=parseDate(to,LocalDate.now());
        Map<String,Object> totals=jdbc.queryForMap(AccountingRepository.Query.Q010,start,end);
        List<Map<String,Object>> invoices=jdbc.query(AccountingRepository.Query.Q011,
                (rs,n)->{Map<String,Object>m=new LinkedHashMap<>();m.put("invoiceNo",rs.getString(1));m.put("taxableValue",rs.getBigDecimal(2));m.put("cgst",rs.getBigDecimal(3));m.put("sgst",rs.getBigDecimal(4));m.put("igst",rs.getBigDecimal(5));m.put("totalTax",rs.getBigDecimal(6));m.put("invoiceTotal",rs.getBigDecimal(7));m.put("createdAt",rs.getTimestamp(8).toInstant().toString());return m;},start,end);
        return Map.of("from",start.toString(),"to",end.toString(),"summary",totals,"invoices",invoices,"disclaimer","Operational summary only; reconcile with books and GST portal before filing.");
    }

    
    public List<Map<String,Object>> gstNotes() {
        return jdbc.query(AccountingRepository.Query.Q012,(rs,n)->{
            Map<String,Object>m=new LinkedHashMap<>();m.put("noteNo",rs.getString(1));m.put("type",rs.getString(2));m.put("invoiceNo",rs.getString(3));m.put("date",rs.getDate(4).toLocalDate().toString());m.put("reason",rs.getString(5));m.put("taxableValue",rs.getBigDecimal(6));m.put("taxAmount",rs.getBigDecimal(7));m.put("totalAmount",rs.getBigDecimal(8));m.put("status",rs.getString(9));return m;});
    }

    
    @Transactional
    public Map<String,Object> createGstNote(GstNoteRequest req) {
        if(req==null||blank(req.invoiceNo)||blank(req.type)||req.taxableValue==null||req.taxableValue.signum()<0||req.taxAmount==null||req.taxAmount.signum()<0) throw bad("Invoice, note type and valid taxable/tax amounts are required");
        String type=req.type.trim().toUpperCase(Locale.ROOT);if(!Set.of("CREDIT","DEBIT").contains(type))throw bad("Note type must be CREDIT or DEBIT");
        Integer count=jdbc.queryForObject(AccountingRepository.Query.Q013,Integer.class,req.invoiceNo);
        if(count==null||count==0)throw bad("GST tax invoice not found");
        BigDecimal total=req.taxableValue.add(req.taxAmount).setScale(2,RoundingMode.HALF_UP);
        String no=(type.equals("CREDIT")?"CN-":"DN-")+LocalDate.now().toString().replace("-","")+"-"+UUID.randomUUID().toString().substring(0,8).toUpperCase(Locale.ROOT);
        jdbc.update(AccountingRepository.Query.Q014,
                no,type,req.invoiceNo,req.date==null?LocalDate.now():req.date,req.reason,req.taxableValue,req.taxAmount,total);
        return Map.of("success",true,"noteNo",no,"type",type,"totalAmount",total,"status","DRAFT");
    }

    private List<Map<String,Object>> accountBalances(String types,LocalDate from,LocalDate to,LocalDate asOf) {
        String[] allowed=types.split(",");String placeholders=String.join(",",Collections.nCopies(allowed.length,"?"));
        String dateClause=asOf!=null?"AND j.journal_date<=?":(from!=null?"AND j.journal_date BETWEEN ? AND ?":"");
        String sql="SELECT a.account_code,a.account_name,a.account_type,COALESCE(SUM(CASE WHEN j.id IS NOT NULL THEN l.debit-l.credit ELSE 0 END),0) AS raw_balance FROM chart_of_account a LEFT JOIN journal_line l ON l.account_code=a.account_code LEFT JOIN journal_entry j ON j.id=l.journal_id "+(dateClause.isEmpty()?"":" "+dateClause)+" WHERE a.account_type IN ("+placeholders+") GROUP BY a.account_code,a.account_name,a.account_type ORDER BY a.account_type,a.account_code";
        List<Object> args=new ArrayList<>();if(asOf!=null)args.add(asOf);else if(from!=null){args.add(from);args.add(to);}args.addAll(Arrays.asList(allowed));
        return jdbc.query(sql,(rs,n)->{String type=rs.getString("account_type");BigDecimal raw=rs.getBigDecimal("raw_balance");BigDecimal balance=("ASSET".equals(type)||"EXPENSE".equals(type))?raw:raw.negate();Map<String,Object>m=new LinkedHashMap<>();m.put("code",rs.getString("account_code"));m.put("name",rs.getString("account_name"));m.put("type",type);m.put("balance",balance);return m;},args.toArray());
    }

    private void seedAccounts() {
        jdbc.update("INSERT INTO chart_of_account(account_code,account_name,account_type,is_system) VALUES ('CASH','Cash in Hand','ASSET',TRUE),('BANK','Bank Account','ASSET',TRUE),('OWNER-CAPITAL','Owner Capital','EQUITY',TRUE),('SALES','Sales Revenue','INCOME',TRUE),('PURCHASES','Purchases','EXPENSE',TRUE),('GST-PAYABLE','GST Payable','LIABILITY',TRUE),('ACCOUNTS-RECEIVABLE','Accounts Receivable','ASSET',TRUE),('ACCOUNTS-PAYABLE','Accounts Payable','LIABILITY',TRUE) ON CONFLICT(account_code) DO NOTHING");
    }
    private String ensureAccount(String code,String name,String type){seedAccounts();jdbc.update(AccountingRepository.Query.Q015,code,name,type);return code;}
    private String paymentAccount(String method){seedAccounts();return "BANK".equals(method)||"BANK_TRANSFER".equals(method)||"UPI".equals(method)||"CARD".equals(method)?"BANK":"CASH";}
    private boolean accountExists(String code){Integer n=jdbc.queryForObject(AccountingRepository.Query.Q016,Integer.class,code.trim().toUpperCase(Locale.ROOT));return n!=null&&n>0;}
    private void postJournal(String ref,LocalDate date,String memo,List<JournalLine> lines){
        BigDecimal debit=BigDecimal.ZERO,credit=BigDecimal.ZERO;for(JournalLine l:lines){if(l.amount.signum()>0)debit=debit.add(l.amount);else credit=credit.add(l.amount.abs());}
        String no="AUTO-"+ref;Long id=jdbc.queryForObject(AccountingRepository.Query.Q017,Long.class,no,date,memo,debit,credit,ref);
        for(JournalLine l:lines)jdbc.update(AccountingRepository.Query.Q006,id,l.accountCode,l.amount.signum()>0?l.amount:BigDecimal.ZERO,l.amount.signum()<0?l.amount.abs():BigDecimal.ZERO);
    }
    private static String slug(String s){String v=s.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+","-").replaceAll("(^-|-$)","");return v.length()>54?v.substring(0,54):v;}
    private static String norm(String s,String d){return blank(s)?d:s.trim().toUpperCase(Locale.ROOT);}
    private static boolean blank(String s){return s==null||s.isBlank();}
    private static ResponseStatusException bad(String s){return new ResponseStatusException(HttpStatus.BAD_REQUEST,s);}
    private static LocalDate parseDate(String s,LocalDate fallback){return blank(s)?fallback:LocalDate.parse(s);}

    
    
    
    
    
    
}
