package in.yashNayan.Bilingsoftware;
import in.yashNayan.Bilingsoftware.service.*;
import in.yashNayan.Bilingsoftware.dto.request.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class BillingTest {
    @Autowired jakarta.persistence.EntityManager entityManager;
    @Autowired in.yashNayan.Bilingsoftware.util.JwtUtil tokens;
    @org.springframework.beans.factory.annotation.Value("${jwt.secret.key}") String key;

    @org.junit.jupiter.api.Test
    void sessionLifetime(){
        var user=org.springframework.security.core.userdetails.User.withUsername("test").password("test").roles("USER").build();
        String token=tokens.generateToken(user);
        assertTrue(tokens.validateToken(token,user));
        assertEquals(21600000L,tokens.extractExpiration(token).getTime()-tokens.extractClaim(token,io.jsonwebtoken.Claims::getIssuedAt).getTime());
        long now=System.currentTimeMillis();
        String legacy=io.jsonwebtoken.Jwts.builder().setSubject("test").setIssuedAt(new java.util.Date(now-22000000L))
                .setExpiration(new java.util.Date(now+3600000L)).signWith(io.jsonwebtoken.SignatureAlgorithm.HS256,key).compact();
        assertThrows(io.jsonwebtoken.JwtException.class,()->tokens.extractUsername(legacy));
    }

    @Autowired FinancialReportService reports;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired PosService pos;
    @Autowired CustomerSalesService sales;
    @Autowired ErpRecordService records;
    @Autowired ObjectMapper mapper;

    @org.junit.jupiter.api.Test
    void missingCostsStayUnknown(){
        var product=mapper.createObjectNode().put("name","Unknown cost").put("sellingPrice",20).put("stock",1);
        String id=(String)records.mutate("products",new Mutation("UPSERT",null,product)).get("id");
        pos.checkout(new CheckoutRequest("Test",null,null,"CASH",BigDecimal.ZERO,false,
                List.of(new CheckoutItem(id,BigDecimal.ONE))));
        entityManager.flush();
        var date=java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        var data=reports.generate(date,date).sections();
        assertNull(data.get("Profit Analysis").getFirst().get("net_profit"));
        assertNull(data.get("Product Sales").getFirst().get("cp"));
    }

    @org.junit.jupiter.api.Test
    void partialPaymentOffsetsReceivableBeforePayout(){
        var product=mapper.createObjectNode().put("name","Partial").put("sellingPrice",100).put("costPrice",50).put("stock",2);
        String id=(String)records.mutate("products",new Mutation("UPSERT",null,product)).get("id");
        var bill=pos.checkout(new CheckoutRequest("Test",null,new BigDecimal("60"),"CASH",BigDecimal.ZERO,false,
                List.of(new CheckoutItem(id,new BigDecimal("2")))));
        entityManager.flush();
        entityManager.clear();
        for(int i=0;i<2;i++){
            var result=sales.createReturn(new ReturnRequest((String)bill.get("invoiceNo"),null,"Test","UPI",
                    List.of(new ReturnItem(id,BigDecimal.ONE,BigDecimal.valueOf(i)))));
            assertEquals(i==0?100:40,((Number)result.get("dueApplied")).intValue());
            assertEquals(i==0?0:60,((Number)result.get("payout")).intValue());
            assertEquals("UPI",result.get("refundMethod"));
        }
    }

    @ParameterizedTest @ValueSource(booleans={true,false})
    void returnsRestoreStock(boolean gst) throws Exception {
        var product=mapper.createObjectNode().put("name","Test").put("sellingPrice",100)
                .put("costPrice",40).put("stock",5).put("reorderLevel",4).put("gstRate",10);
        String id=(String)records.mutate("products",new Mutation("UPSERT",null,product)).get("id");
        assertTrue(id.matches("[0-9]{7}"));
        var bill=pos.checkout(new CheckoutRequest("Test",null,null,"CASH",BigDecimal.TEN,gst,
                List.of(new CheckoutItem(id,BigDecimal.valueOf(2)))));
        entityManager.flush();
        entityManager.clear();
        String invoice=(String)bill.get("invoiceNo");
        assertTrue(invoice.matches("[0-9]{7}"));
        var today=java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        assertTrue(reports.generate(today.plusYears(1),today.plusYears(1)).empty());
        assertThrows(ResponseStatusException.class,()->reports.generate(today,today.minusDays(1)));
        jdbc.update("insert into expense_entry(expense_no,expense_date,category,amount) values(?,?,?,?)",invoice,today,"Rent",10);
        var report=reports.generate(today,today).sections();
        assertEquals(1,report.get("Low Stock").size());
        assertEquals(100,((Number)report.get("Profit Analysis").getFirst().get("net_profit")).intValue());
        assertEquals(gst?20:0,((Number)report.get("GST Report").getFirst().get("gst")).intValue());
        for(int i=0;i<2;i++){
            var request=new ReturnRequest(invoice,null,"Test","CASH",List.of(new ReturnItem(id,BigDecimal.ONE,BigDecimal.valueOf(i))));
            assertEquals(new BigDecimal(gst?"105.00":"95.00"),sales.createReturn(request).get("refundAmount"));
            var after=reports.generate(today.minusDays(29),today).sections();
            if(i==0){
                assertThrows(ResponseStatusException.class,()->sales.createReturn(request));
                var mock=org.springframework.test.web.servlet.setup.MockMvcBuilders
                    .standaloneSetup(new in.yashNayan.Bilingsoftware.controller.FinancialReportController(reports)).build();
                var result=mock.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/erp/reports/financial").param("from",today.toString()).param("to",today.toString()))
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()).andReturn();
                assertEquals(45,mapper.readTree(result.getResponse().getContentAsByteArray())
                    .at("/sections/Profit Analysis/0/net_profit").asInt());
                if(gst && Boolean.getBoolean("retail.browserFixture")){
                    mapper.writeValue(new java.io.File("target/browser-report.json"),java.util.Map.of(
                        "report",reports.generate(today,today),"invoices",pos.invoices(),"returns",sales.returns()));
                }
            }
            assertEquals(i+1,after.get("Returns").size());
            assertEquals(1,after.get("Invoice Details").size());
            assertEquals(i==0?45:-10,((Number)after.get("Profit Analysis").getFirst().get("net_profit")).intValue());
            assertEquals(i==0?"Partial":"Full",pos.invoices().stream().filter(r->invoice.equals(r.get("invoiceNo"))).findFirst().orElseThrow().get("returnStatus"));
        }
        assertEquals(5,mapper.valueToTree(records.list("products").stream().filter(r->id.equals(r.get("id"))).findFirst().orElseThrow()).path("data").path("stock").asInt());
        assertThrows(ResponseStatusException.class,()->sales.createReturn(new ReturnRequest(invoice,null,"Test","CASH",List.of(new ReturnItem(id,BigDecimal.ONE,null)))));
    }
}
