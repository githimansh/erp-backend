package in.yashNayan.Bilingsoftware;

import in.yashNayan.Bilingsoftware.service.*;
import in.yashNayan.Bilingsoftware.dto.request.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

// Requires an isolated disposable database. The two workers need committed setup data.
@SpringBootTest
@EnabledIfSystemProperty(named="retail.disposableDatabase",matches="true")
class ZConcurrentReturnTest {
    @Autowired PosService pos;
    @Autowired CustomerSalesService sales;
    @Autowired ErpRecordService records;
    @Autowired ObjectMapper mapper;

    @Test void concurrentRequestsSettleOnce() throws Exception {
        var product=mapper.createObjectNode().put("name","Concurrency").put("sellingPrice",100).put("costPrice",50).put("stock",2);
        String id=(String)records.mutate("products",new Mutation("UPSERT",null,product)).get("id");
        String invoice=(String)pos.checkout(new CheckoutRequest("Test",null,null,"CASH",BigDecimal.ZERO,false,
                List.of(new CheckoutItem(id,new BigDecimal("2"))))).get("invoiceNo");
        var barrier=new CyclicBarrier(2);
        Callable<Integer> task=()->{
            barrier.await(10,TimeUnit.SECONDS);
            try{
                sales.createReturn(new ReturnRequest(invoice,null,"Test","CASH",
                    List.of(new ReturnItem(id,BigDecimal.ONE,BigDecimal.ZERO))));
                return 1;
            }catch(ResponseStatusException ex){
                assertTrue(ex.getReason().contains("history changed"));
                return 0;
            }
        };
        try(var pool=Executors.newFixedThreadPool(2)){
            var a=pool.submit(task);
            var b=pool.submit(task);
            assertEquals(1,a.get(20,TimeUnit.SECONDS)+b.get(20,TimeUnit.SECONDS));
        }
        assertEquals(1,sales.returns().stream().filter(r->invoice.equals(r.get("invoiceNo"))).count());
        assertEquals(1,mapper.valueToTree(records.list("products").stream().filter(r->id.equals(r.get("id"))).findFirst().orElseThrow()).path("data").path("stock").asInt());
    }
}
