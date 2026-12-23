package in.yashNayan.Bilingsoftware;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import in.yashNayan.Bilingsoftware.dto.UserRequest;
import in.yashNayan.Bilingsoftware.service.UserService;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"erp.backup.directory=target/test-backups", "erp.backup.schedule.enabled=false", "aws.s3.enabled=false", "erp.frontend-url=https://shop.pages.dev/", "razorpay.key.id=", "razorpay.key.secret="})
@AutoConfigureMockMvc(print = org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint.NONE)
@Transactional
class DeploymentTest {
    @Autowired MockMvc mvc;
    @Autowired UserService users;
    @Autowired ObjectMapper json;
    private final String password = UUID.randomUUID().toString();

    @Autowired in.yashNayan.Bilingsoftware.audit.StockAlertScheduler alerts;
    @Autowired in.yashNayan.Bilingsoftware.service.BackupService backups;
    @Autowired org.springframework.context.ApplicationContext context;

    @Test void stockScanAndCloudDefaults() {
        alerts.createDailyStockAlerts();
        assertFalse(context.containsBean("scheduledBackup"));
        assertFalse(context.containsBean("s3Client"));
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="retail.nativeBackup", matches="true")
    void nativeBackup() {
        var result = backups.createBackup(null, "integration-test");
        long id = ((Number)result.get("id")).longValue();
        assertEquals(true, backups.verify(id).get("valid"));
        assertEquals(false, backups.restoreDryRun(id).get("restoreExecuted"));
    }

    @Test void healthAndCors() throws Exception {
        mvc.perform(get("/health")).andExpect(status().isOk()).andExpect(content().string("{\"status\":\"UP\"}"));
        for (String origin : new String[]{"https://shop.pages.dev", "http://localhost:5173"}) {
            mvc.perform(options("/dashboard").header("Origin", origin)
                    .header("Access-Control-Request-Method", "GET")
                    .header("Access-Control-Request-Headers", "authorization"))
                    .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", origin));
        }
        mvc.perform(get("/health").header("Origin", "https://other.invalid")).andExpect(status().isForbidden());
        mvc.perform(get("/dashboard")).andExpect(status().isUnauthorized());
    }

    private JsonNode call(MockHttpServletRequestBuilder request, String auth, int code) throws Exception {
        if (auth != null) request.header("Authorization", auth);
        byte[] body = mvc.perform(request).andExpect(status().is(code)).andReturn().getResponse().getContentAsByteArray();
        return json.readTree(body);
    }

    private MockHttpServletRequestBuilder send(String path, Object payload) throws Exception {
        return post(path).contentType("application/json").content(json.writeValueAsBytes(payload));
    }

    private String login(String email) throws Exception {
        return "Bearer " + call(send("/login", Map.of("email", email, "password", password)), null, 200)
                .required("token").asText();
    }

    private JsonNode upload(String type, Map<String, ?> data, String auth) throws Exception {
        String url = type.equals("item") ? "/admin/items" : "/admin/categories";
        return call(multipart(url).file(new MockMultipartFile(type, json.writeValueAsBytes(data)))
                .file(new MockMultipartFile("file","sample.png","image/png",new byte[]{1,2,3})), auth, 201);
    }

    @Test void retailJourney() throws Exception {
        var admin = new UserRequest();
        admin.setEmail(UUID.randomUUID()+"@example.invalid");
        admin.setRole("ROLE_ADMIN");
        admin.setName("Test administrator");
        admin.setPassword(password);
        users.createUser(admin);
        String auth = login(admin.getEmail());
        String email = UUID.randomUUID()+"@example.invalid";
        var user = call(send("/admin/register", Map.of("name","Clerk","email",email,
                "password",password,"role","ROLE_USER")), auth, 201);
        String clerk = login(email);
        mvc.perform(get("/admin/users").header("Authorization", clerk)).andExpect(status().isForbidden());
        assertTrue(call(get("/admin/users"), auth, 200).size() >= 2);
        var category = upload("category", Map.of("name","Test group","description","Test","bgColor","#ffffff"),auth);
        String group = category.required("categoryId").asText();
        var item = upload("item", Map.of("name","Example","description","Test","price",25,"categoryId",group),auth);
        String id = item.required("itemId").asText();
        assertFalse(call(get("/categories"),clerk,200).isEmpty());
        assertFalse(call(get("/items"),clerk,200).isEmpty());
        mvc.perform(get(item.required("imgUrl").asText().substring("/api/v1.0".length())).header("Authorization", clerk))
                .andExpect(status().isOk()).andExpect(content().bytes(new byte[]{1,2,3}));
        var order = call(send("/orders",Map.of("customerName","Example","phoneNumber","0000000000",
                "paymentMethod","UPI","subtotal",25,"grandTotal",25,"tax",0,
                "cartItems",java.util.List.of(Map.of("name","Example","price",25,"itemId",id,"quantity",1)))),clerk,201);
        String ref = order.required("orderId").asText();
        mvc.perform(send("/payments/create-order",Map.of("amount",25,"currency","INR","orderId",ref))
                .header("Authorization",clerk)).andExpect(status().isServiceUnavailable());
        call(get("/orders/latest"),clerk,200);
        call(get("/dashboard"),clerk,200);
        call(post("/orders/delete/"+ref),clerk,204);
        call(post("/admin/items/delete/"+id),auth,204);
        call(post("/admin/categories/delete/"+group),auth,204);
        call(post("/admin/users/delete/"+user.required("userId").asText()),auth,204);
    }
}
