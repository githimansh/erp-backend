package in.yashNayan.Bilingsoftware.repository;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import lombok.RequiredArgsConstructor;
import java.util.*;

@Repository
@RequiredArgsConstructor
public class FinancialReportRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public Map<String,List<Map<String,Object>>> fetch(Map<String,Object> dates) {
        Map<String,List<Map<String,Object>>> result=new LinkedHashMap<>();
        result.put("Invoice Details", jdbc.queryForList("""
            select invoice_no as invoice, (created_at at time zone 'Asia/Kolkata')::date as date,
                customer_name as customer, subtotal as gross,discount,tax_total as gst,grand_total as billed,
                paid_amount as paid,due_amount as original_due,case when include_gst then 'GST' else 'Non-GST' end as type
            from pos_invoice where created_at>=:start and created_at<:end order by created_at desc
            """,dates));
        result.put("Returns",jdbc.queryForList("""
            select r.return_no as reference,r.invoice_no as invoice,(r.created_at at time zone 'Asia/Kolkata')::date as date,
              r.customer_name as customer,r.refund_method as method,r.reason,r.refund_amount as refund,r.due_applied,r.refund_amount-r.due_applied as payout,
              string_agg(x->>'productName'||' x '||(x->>'quantity'),', ') as products,
              case when bool_and(x->>'taxAmount' is not null or p.tax_total=0)
                then sum(coalesce((x->>'taxAmount')::numeric,0)) end as gst
            from sales_return r join pos_invoice p using(invoice_no)
            cross join lateral jsonb_array_elements(r.items_payload) x
            where r.created_at>=:start and r.created_at<:end
            group by r.id order by r.created_at desc
            """,dates));
        result.put("Product Sales",jdbc.queryForList(PRODUCTS,dates));
        result.put("GST Report",jdbc.queryForList("""
            select coalesce(sum(p.subtotal-p.discount) filter(where p.include_gst),0) taxable,
                sum(g.cgst) cgst,sum(g.sgst) sgst,sum(g.igst) igst,
                coalesce(sum(p.tax_total) filter(where g.id is null),0) unclassified_gst,
                coalesce(sum(p.tax_total),0) gst,
                coalesce(sum(p.grand_total) filter(where not p.include_gst),0) non_gst_sales
            from pos_invoice p left join gst_tax_invoice g using(invoice_no)
            where p.created_at>=:start and p.created_at<:end
            """,dates));
        result.put("GST by rate and HSN",jdbc.queryForList("""
            select (x->>'gstRate')::numeric rate,coalesce(x->>'hsnSac','Unspecified') hsn,
                   sum((x->>'taxAmount')::numeric) gst
            from pos_invoice p cross join lateral jsonb_array_elements(p.items_payload) x
            where include_gst and created_at>=:start and created_at<:end group by 1,2 order by 1,2
            """,dates));
        result.put("Expenses",jdbc.queryForList("""
            select expense_date as date,expense_no as reference,category,description,payment_method as method,amount
            from expense_entry where expense_date between :first and :last order by expense_date desc
            """,dates));
        result.put("Expense breakdown",jdbc.queryForList("""
            select expense_date as date,category,count(*) transactions,sum(amount) amount from expense_entry
            where expense_date between :first and :last group by grouping sets ((expense_date),(category))
            order by 1,2
            """,dates));
        result.put("Inventory & Stock",jdbc.queryForList("""
            with stock as (select record_key product_id,payload->>'name' product,
              coalesce(nullif(payload->>'stock','')::numeric,0) quantity,
              nullif(payload->>'costPrice','')::numeric cp,
              coalesce(nullif(payload->>'reorderLevel','')::numeric,0) reorder_level
              from erp_record where module_key='products')
            select *,case when quantity=0 then 0 else quantity*cp end valuation,
              case when quantity<=0 then 'Out of stock' when quantity<=reorder_level then 'Low' else 'Available' end status
              from stock order by product
            """,dates));
        result.put("Stock movements",jdbc.queryForList("""
            select (created_at at time zone 'Asia/Kolkata')::date as date,product_id,product_name product,
              movement_type as movement,quantity,reference_no as reference from stock_ledger
            where created_at>=:start and created_at<:end order by created_at desc
            """,dates));
        result.put("Customer Report",jdbc.queryForList("""
            with sales as (
              select coalesce(nullif(trim(customer_phone),''),customer_name) identity_key,
                max(customer_name) customer,count(*) invoices,sum(grand_total) billed,sum(due_amount) original_due
              from pos_invoice where created_at>=:start and created_at<:end group by 1),
            people as (
              select coalesce(nullif(trim(payload->>'phone'),''),payload->>'name') identity_key,
                max(payload->>'name') customer,count(*) profiles,
                count(*) filter(where created_at>=:start and created_at<:end) new_profiles,
                sum(coalesce(balance,0)) current_ledger
              from erp_record left join (select customer_id,sum(debit-credit) balance from customer_ledger group by 1) l
              on customer_id=record_key where module_key='customers' group by 1)
            select identity_key,coalesce(s.customer,p.customer) customer,profiles,new_profiles,invoices,billed,original_due,current_ledger
            from sales s full join people p using(identity_key) order by billed desc nulls last
            """,dates));
        result.put("Purchases received",jdbc.queryForList("""
            select purchase_no as reference,(received_at at time zone 'Asia/Kolkata')::date as date,
              supplier_name as supplier,subtotal as purchase_cost,tax_total as gst,grand_total as billed
            from purchase_order where received_at>=:start and received_at<:end order by received_at desc
            """,dates));
        return result;
    }

    // Allocate the invoice discount by cumulative rounding, matching the refund service.
    private static final String PRODUCTS="""
        with lines as (
          select p.invoice_no,p.subtotal,p.discount,x,ord,
             (x->>'quantity')::numeric qty,(x->>'unitPrice')::numeric price,
             (x->>'costPrice')::numeric cp
          from pos_invoice p cross join lateral jsonb_array_elements(items_payload) with ordinality t(x,ord)
          where p.created_at>=:start and p.created_at<:end),
        running as (
          select *,sum(qty*price) over(partition by invoice_no order by ord) cumulative from lines),
        events as (
          select x->>'productId' id,x->>'productName' product,qty sold,0::numeric returned,qty*price gross,
            coalesce(round(cumulative*discount/nullif(subtotal,0),2)
                   -round((cumulative-qty*price)*discount/nullif(subtotal,0),2),0) discount,
            0::numeric refunded,round(qty*cp,2) sale_cost,0::numeric reversed_cost
          from running
          union all
          select x->>'productId',x->>'productName',0,(x->>'quantity')::numeric,0,0,
             (x->>'refundAmount')::numeric-coalesce((x->>'taxAmount')::numeric,case when p.tax_total=0 then 0 end),
             0,round((x->>'quantity')::numeric*(original->>'costPrice')::numeric,2)
          from sales_return r join pos_invoice p using(invoice_no)
          cross join lateral jsonb_array_elements(r.items_payload) x
          left join lateral (select item as original from jsonb_array_elements(p.items_payload) item
             where item->>'productId'=x->>'productId' limit 1) match_line on true
          where r.created_at>=:start and r.created_at<:end
          union all select record_key,payload->>'name',0,0,0,0,0,0,0 from erp_record where module_key='products'),
        totals as (
          select id product_id,max(product) product,sum(sold) sold,sum(returned) returned,sum(sold-returned) net_quantity,
            sum(gross) gross,sum(discount) discount,
            case when bool_and(refunded is not null) then sum(gross-discount-refunded) end revenue,
            case when bool_and(sale_cost is not null) then sum(sale_cost) end purchase_cost,
            case when bool_and(sale_cost is not null and reversed_cost is not null) then sum(sale_cost-reversed_cost) end cogs
          from events group by id)
        select *,round(gross/nullif(sold,0),2) sp,round(purchase_cost/nullif(sold,0),2) cp,
          round((gross-discount-purchase_cost)/nullif(sold,0),2) profit_per_unit,revenue-cogs profit
        from totals order by sold desc,product
        """;
}
