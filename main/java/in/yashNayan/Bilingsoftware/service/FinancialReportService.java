package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.dto.response.FinancialReport;
import in.yashNayan.Bilingsoftware.repository.FinancialReportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.math.*;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class FinancialReportService {
    private final FinancialReportRepository repository;
    private static final ZoneId STORE=ZoneId.of("Asia/Kolkata");

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public FinancialReport generate(LocalDate from,LocalDate to) {
        if(from==null || to==null || from.isAfter(to) || from.getYear()<1 || to.getYear()>9999)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Select a valid date range in chronological order.");
        var data=repository.fetch(Map.of("first",from,"last",to,"start",from.atStartOfDay(STORE).toOffsetDateTime(),
                "end",to.plusDays(1).atStartOfDay(STORE).toOffsetDateTime()));
        var invoices=data.get("Invoice Details");
        var products=data.get("Product Sales");
        var returns=data.get("Returns");
        var stock=data.get("Inventory & Stock");
        var people=data.get("Customer Report");
        var expenses=data.get("Expenses");
        var gross=sum(invoices,"gross");
        var discount=sum(invoices,"discount");
        var refunds=sum(returns,"refund");
        var taxBack=known(returns,"gst");
        var salesReturns=subtract(refunds,taxBack);
        var revenue=subtract(gross.subtract(discount),salesReturns);
        var cost=known(products,"cogs");
        var profit=subtract(revenue,cost);
        var spending=sum(expenses,"amount");
        var low=stock.stream().filter(r->!"Available".equals(r.get("status"))).toList();
        var summary=new LinkedHashMap<String,Object>();
        summary.put("billed",sum(invoices,"billed"));
        summary.put("invoices",invoices.size());
        summary.put("completed_orders",invoices.size());
        summary.put("customers_served",people.stream().filter(p->p.get("invoices")!=null).count());
        summary.put("profiles",sum(people,"profiles"));
        summary.put("new_profiles",sum(people,"new_profiles"));
        summary.put("return_count",returns.size());
        summary.put("refund",refunds);
        summary.put("net_billed",sum(invoices,"billed").subtract(refunds));
        summary.put("purchase_cost",sum(data.get("Purchases received"),"purchase_cost"));
        summary.put("discount_percent",percent(discount,gross));
        summary.put("expense_count",expenses.size());
        summary.put("products",stock.size());
        summary.put("quantity",sum(stock,"quantity"));
        summary.put("valuation",known(stock,"valuation"));
        summary.put("low_or_out",low.size());
        summary.put("out_of_stock",stock.stream().filter(r->"Out of stock".equals(r.get("status"))).count());
        var sold=products.stream().filter(r->number(r,"sold").signum()>0).toList();
        if(!sold.isEmpty()){
            summary.put("most_sold",sold.getFirst().get("product"));
            summary.put("least_sold",sold.getLast().get("product"));
        }
        var pnl=new LinkedHashMap<String,Object>();
        pnl.put("gross",gross);
        pnl.put("discount",discount);
        pnl.put("sales_returns",salesReturns);
        pnl.put("net_sales",revenue);
        pnl.put("cogs",cost);
        pnl.put("gross_profit",profit);
        pnl.put("expenses",spending);
        pnl.put("net_profit",subtract(profit,spending));
        var sections=new LinkedHashMap<String,List<Map<String,Object>>>();
        sections.put("Sales Summary",List.of(summary));
        sections.put("Profit Analysis",List.of(pnl));
        sections.putAll(data);
        sections.put("SP and CP Analysis",project(products,"product_id","product","sp","cp","sold","gross","purchase_cost","profit_per_unit","profit"));
        sections.put("Discount Report",project(invoices,"invoice","date","gross","discount"));
        sections.get("Discount Report").forEach(r->r.put("discount_percent",percent(number(r,"discount"),number(r,"gross"))));
        sections.put("Low Stock",low);
        sections.put("No sales",project(products.stream().filter(r->number(r,"sold").signum()==0).toList(),"product_id","product"));
        sections.get("GST Report").getFirst().put("refunded_gst",taxBack);
        boolean empty=invoices.isEmpty()&&returns.isEmpty()&&expenses.isEmpty()&&data.get("Purchases received").isEmpty()
                && data.get("Stock movements").isEmpty()&&sum(people,"new_profiles").signum()==0;
        return new FinancialReport(from,to,Instant.now(),empty,sections);
    }

    private static List<Map<String,Object>> project(List<Map<String,Object>> rows,String... keys){
        return rows.stream().map(row->{
            Map<String,Object> output=new LinkedHashMap<>();
            for(String key:keys) output.put(key,row.get(key));
            return output;
        }).toList();
    }
    private static BigDecimal number(Map<String,Object> row,String key){
        return row.get(key)==null ? BigDecimal.ZERO : new BigDecimal(row.get(key).toString());
    }
    private static BigDecimal sum(List<Map<String,Object>> rows,String key){
        return rows.stream().map(r->number(r,key)).reduce(BigDecimal.ZERO,BigDecimal::add);
    }
    private static BigDecimal known(List<Map<String,Object>> rows,String key){
        return rows.stream().anyMatch(r->r.get(key)==null)?null:sum(rows,key);
    }
    private static BigDecimal subtract(BigDecimal a,BigDecimal b){
        return a==null||b==null?null:a.subtract(b);
    }
    private static BigDecimal percent(BigDecimal n,BigDecimal base){
        return base.signum()==0?null:n.movePointRight(2).divide(base,2,RoundingMode.HALF_UP);
    }
}
