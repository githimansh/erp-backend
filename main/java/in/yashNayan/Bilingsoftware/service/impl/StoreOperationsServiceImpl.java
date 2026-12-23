package in.yashNayan.Bilingsoftware.service.impl;

import in.yashNayan.Bilingsoftware.dto.request.*;

import in.yashNayan.Bilingsoftware.service.StoreOperationsService;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import in.yashNayan.Bilingsoftware.repository.StoreOperationsRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class StoreOperationsServiceImpl implements StoreOperationsService {
    private final StoreOperationsRepository jdbc;
    private final ObjectMapper mapper;

    
    public Map<String,Object> overview() {
        BigDecimal sales = scalarMoney("SELECT COALESCE(SUM(grand_total),0) FROM pos_invoice WHERE created_at::date=CURRENT_DATE");
        Integer orders = scalarInt("SELECT COUNT(*) FROM pos_invoice WHERE created_at::date=CURRENT_DATE");
        Integer products = scalarInt("SELECT COUNT(*) FROM erp_record WHERE module_key='products'");
        Integer lowStock = scalarInt("""
            SELECT COUNT(*) FROM erp_record
            WHERE module_key='products'
              AND COALESCE(NULLIF(payload->>'stock','')::numeric,0)
                  <= COALESCE(NULLIF(payload->>'reorderLevel','')::numeric,5)
            """);
        Integer stores = scalarInt("SELECT COUNT(*) FROM erp_record WHERE module_key='stores'");
        Integer employees = scalarInt("SELECT COUNT(*) FROM erp_record WHERE module_key='employees'");
        List<Map<String,Object>> trend = jdbc.query(StoreOperationsRepository.Query.Q001,(rs,n)->Map.of("date",rs.getDate("sale_date").toLocalDate().toString(),"sales",rs.getBigDecimal("sales")));
        List<Map<String,Object>> topProducts = jdbc.query(StoreOperationsRepository.Query.Q002,(rs,n)->Map.of("productName",Objects.toString(rs.getString(1),"Product"),"quantity",rs.getBigDecimal(2),"revenue",rs.getBigDecimal(3)));
        List<Map<String,Object>> alerts = jdbc.query(StoreOperationsRepository.Query.Q003,(rs,n)->Map.of("productId",rs.getString(1),"productName",Objects.toString(rs.getString(2),"Product"),"stock",rs.getBigDecimal(3),"reorderLevel",rs.getBigDecimal(4)));
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("salesToday",sales);out.put("ordersToday",orders);out.put("productCount",products);
        out.put("lowStockCount",lowStock);out.put("storeCount",stores);out.put("employeeCount",employees);
        out.put("salesTrend",trend);out.put("topProducts",topProducts);out.put("lowStockAlerts",alerts);
        return out;
    }

    
    public List<Map<String,Object>> stores(){return listRecords("stores");}

    
    public Map<String,Object> saveStore(RecordRequest req){
        if(req==null||req.data==null)throw bad("Store data is required");
        String code=text(req.data,"code").toUpperCase(Locale.ROOT);
        String name=text(req.data,"storeName");
        if(code.isBlank()||name.isBlank())throw bad("Store code and store name are required");
        ObjectNode data=req.data.deepCopy();data.put("code",code);data.put("storeName",name);
        return saveRecord("stores",code,data);
    }

    
    public List<Map<String,Object>> employees(){return listRecords("employees");}

    
    public Map<String,Object> saveEmployee(RecordRequest req){
        if(req==null||req.data==null)throw bad("Employee data is required");
        String employeeCode=text(req.data,"employeeCode");
        if(employeeCode.isBlank())employeeCode=text(req.data,"email");
        if(employeeCode.isBlank())throw bad("Employee code or email is required");
        ObjectNode data=req.data.deepCopy();
        String role=text(data,"role").toUpperCase(Locale.ROOT);
        if(!Set.of("OWNER","ADMIN","MANAGER","CASHIER","INVENTORY","ACCOUNTANT","VIEWER").contains(role))
            throw bad("Role must be OWNER, ADMIN, MANAGER, CASHIER, INVENTORY, ACCOUNTANT or VIEWER");
        data.put("role",role);
        if(!data.has("status"))data.put("status","ACTIVE");
        return saveRecord("employees",employeeCode,data);
    }

    
    public List<Map<String,Object>> branchInventory(String storeCode){
        if(blank(storeCode)) return jdbc.query(StoreOperationsRepository.Query.Q004,(rs,n)->inventoryRow(rs));
        return jdbc.query(StoreOperationsRepository.Query.Q005,(rs,n)->inventoryRow(rs),storeCode.trim().toUpperCase(Locale.ROOT));
    }

    
    @Transactional
    public Map<String,Object> adjustBranchInventory(BranchStockRequest req){
        if(req==null||blank(req.storeCode)||blank(req.productId)||req.quantity==null||req.quantity.signum()==0)
            throw bad("storeCode, productId and non-zero quantity are required");
        String store=req.storeCode.trim().toUpperCase(Locale.ROOT);
        ensureStore(store);
        Product product=product(req.productId);
        BigDecimal current=branchQty(store,req.productId,true);
        BigDecimal next=current.add(req.quantity);
        if(next.signum()<0)throw bad("Branch stock cannot become negative");
        jdbc.update(StoreOperationsRepository.Query.Q006,store,req.productId,product.name,next);
        jdbc.update(StoreOperationsRepository.Query.Q007,store,req.productId,product.name,req.quantity.signum()>0?"ADJUSTMENT_IN":"ADJUSTMENT_OUT",
                req.quantity,req.referenceNo,blank(req.note)?"Branch stock adjustment":req.note);
        audit("BRANCH_STOCK_ADJUST", "BRANCH_INVENTORY",store+":"+req.productId,Map.of("quantity",req.quantity,"newBalance",next));
        return Map.of("success",true,"storeCode",store,"productId",req.productId,"previousQuantity",current,"newQuantity",next);
    }

    
    public List<Map<String,Object>> transfers(){
        return jdbc.query(StoreOperationsRepository.Query.Q008,
            (rs,n)->{
                Map<String,Object> m=new LinkedHashMap<>();long id=rs.getLong("id");
                m.put("id",id);m.put("transferNo",rs.getString("transfer_no"));m.put("sourceStore",rs.getString("source_store"));
                m.put("destinationStore",rs.getString("destination_store"));m.put("status",rs.getString("status"));
                m.put("note",rs.getString("note"));m.put("createdAt",rs.getTimestamp("created_at").toInstant().toString());
                m.put("dispatchedAt",rs.getTimestamp("dispatched_at")==null?null:rs.getTimestamp("dispatched_at").toInstant().toString());
                m.put("receivedAt",rs.getTimestamp("received_at")==null?null:rs.getTimestamp("received_at").toInstant().toString());
                m.put("items",transferLines(id));return m;
            });
    }

    
    @Transactional
    public Map<String,Object> createTransfer(TransferRequest req){
        if(req==null||blank(req.sourceStore)||blank(req.destinationStore)||req.items==null||req.items.isEmpty())
            throw bad("Source, destination and at least one item are required");
        String source=req.sourceStore.trim().toUpperCase(Locale.ROOT),dest=req.destinationStore.trim().toUpperCase(Locale.ROOT);
        if(source.equals(dest))throw bad("Source and destination stores must be different");
        ensureStore(source);ensureStore(dest);
        String no="TRF-"+LocalDate.now().toString().replace("-","")+"-"+UUID.randomUUID().toString().substring(0,8).toUpperCase(Locale.ROOT);
        Long id=jdbc.queryForObject(StoreOperationsRepository.Query.Q009,Long.class,no,source,dest,req.note);
        for(TransferItem item:req.items){
            if(blank(item.productId)||item.quantity==null||item.quantity.signum()<=0)throw bad("Each transfer item needs a product and positive quantity");
            Product p=product(item.productId);
            BigDecimal available=branchQty(source,item.productId,true);
            if(available.compareTo(item.quantity)<0)throw bad("Insufficient source branch stock for "+p.name+". Available: "+available);
            jdbc.update(StoreOperationsRepository.Query.Q010,id,item.productId,p.name,item.quantity);
        }
        audit("TRANSFER_CREATED","STOCK_TRANSFER",no,Map.of("source",source,"destination",dest,"items",req.items.size()));
        return Map.of("success",true,"id",id,"transferNo",no,"status","DRAFT");
    }

    
    @Transactional
    public Map<String,Object> dispatchTransfer(long id){
        Map<String,Object> transfer=transferHeader(id,true);
        if(!"DRAFT".equals(transfer.get("status")))throw bad("Only DRAFT transfers can be dispatched");
        String source=(String)transfer.get("sourceStore");String no=(String)transfer.get("transferNo");
        for(Map<String,Object> line:transferLines(id)){
            String productId=(String)line.get("productId");BigDecimal qty=(BigDecimal)line.get("quantity");
            BigDecimal current=branchQty(source,productId,true);if(current.compareTo(qty)<0)throw bad("Source stock changed; insufficient stock to dispatch");
            jdbc.update(StoreOperationsRepository.Query.Q011,qty,source,productId);
            jdbc.update(StoreOperationsRepository.Query.Q012,
                source,productId,line.get("productName"),"TRANSFER_OUT",qty.negate(),no,"Transfer dispatched");
        }
        jdbc.update(StoreOperationsRepository.Query.Q013,id);
        audit("TRANSFER_DISPATCHED","STOCK_TRANSFER",no,Map.of("source",source));
        return Map.of("success",true,"transferNo",no,"status","IN_TRANSIT");
    }

    
    @Transactional
    public Map<String,Object> receiveTransfer(long id){
        Map<String,Object> transfer=transferHeader(id,true);
        if(!"IN_TRANSIT".equals(transfer.get("status")))throw bad("Only IN_TRANSIT transfers can be received");
        String dest=(String)transfer.get("destinationStore");String no=(String)transfer.get("transferNo");
        for(Map<String,Object> line:transferLines(id)){
            String productId=(String)line.get("productId");BigDecimal qty=(BigDecimal)line.get("quantity");
            String name=(String)line.get("productName");
            jdbc.update(StoreOperationsRepository.Query.Q014,dest,productId,name,qty);
            jdbc.update(StoreOperationsRepository.Query.Q012,
                dest,productId,name,"TRANSFER_IN",qty,no,"Transfer received");
        }
        jdbc.update(StoreOperationsRepository.Query.Q015,id);
        audit("TRANSFER_RECEIVED","STOCK_TRANSFER",no,Map.of("destination",dest));
        return Map.of("success",true,"transferNo",no,"status","RECEIVED");
    }

    
    public List<Map<String,Object>> branchMovements(String storeCode){
        String sql="SELECT id,store_code,product_id,product_name,movement_type,quantity,reference_no,note,created_at FROM erp_phase7_stock_movement"+
                (blank(storeCode)?"":" WHERE store_code=?")+" ORDER BY created_at DESC LIMIT 500";
        return blank(storeCode)?jdbc.query(sql,(rs,n)->movementRow(rs)):jdbc.query(sql,(rs,n)->movementRow(rs),storeCode.trim().toUpperCase(Locale.ROOT));
    }

    
    public Map<String,Object> barcodeLookup(String code){
        if(blank(code))throw bad("Barcode or SKU is required");
        List<Map<String,Object>> rows=jdbc.query(StoreOperationsRepository.Query.Q016,(rs,n)->{
                try {JsonNode p=mapper.readTree(rs.getString(2));Map<String,Object>m=new LinkedHashMap<>();
                    m.put("productId",rs.getString(1));m.put("name",p.path("name").asText("Product"));
                    m.put("sku",p.path("sku").asText(""));m.put("barcode",p.path("barcode").asText(""));
                    m.put("sellingPrice",p.path("sellingPrice").asText("0"));m.put("stock",p.path("stock").asText("0"));return m;
                }catch(Exception e){throw new IllegalStateException(e);}
            },code.trim(),code.trim(),code.trim());
        if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"No product matches this barcode or SKU");
        return rows.get(0);
    }

    
    public Map<String,Object> createBarcodeLabel(RecordRequest req){
        if(req==null||req.data==null)throw bad("Barcode label data is required");
        String productId=text(req.data,"productId");
        Product p=product(productId);
        ObjectNode data=req.data.deepCopy();data.put("productName",p.name);
        if(!data.has("barcode")||data.path("barcode").asText().isBlank())data.put("barcode",p.barcode);
        int qty=data.path("labelQuantity").asInt(1);if(qty<1||qty>1000)throw bad("Label quantity must be between 1 and 1000");
        return saveRecord("barcode",UUID.randomUUID().toString(),data);
    }

    
    public Map<String,Object> loyaltyAccount(String customerKey){
        List<Map<String,Object>> rows=jdbc.query(StoreOperationsRepository.Query.Q017,(rs,n)->Map.of("balance",rs.getLong("balance"),"entries",rs.getInt("entries")),customerKey);
        long balance=rows.isEmpty()?0:((Number)rows.get(0).get("balance")).longValue();
        List<Map<String,Object>> ledger=jdbc.query(StoreOperationsRepository.Query.Q018,(rs,n)->Map.of("id",rs.getLong(1),"type",rs.getString(2),"points",rs.getLong(3),
                "referenceNo",Objects.toString(rs.getString(4),""),"note",Objects.toString(rs.getString(5),""),
                "createdAt",rs.getTimestamp(6).toInstant().toString()),customerKey);
        return Map.of("customerKey",customerKey,"balance",balance,"ledger",ledger);
    }

    
    @Transactional
    public Map<String,Object> loyaltyEntry(LoyaltyRequest req){
        if(req==null||blank(req.customerKey)||req.points==null||req.points<=0)throw bad("Customer key and positive points are required");
        String type=blank(req.type)?"EARN":req.type.trim().toUpperCase(Locale.ROOT);
        if(!Set.of("EARN","REDEEM","ADJUST").contains(type))throw bad("Type must be EARN, REDEEM or ADJUST");
        long delta="REDEEM".equals(type)?-req.points:("ADJUST".equals(type)?req.adjustment==null?req.points:req.adjustment:req.points);
        jdbc.queryForList(StoreOperationsRepository.Query.Q019, req.customerKey);
        Long balance=jdbc.queryForObject(StoreOperationsRepository.Query.Q020,Long.class,req.customerKey);
        long current=balance==null?0:balance;
        if(current+delta<0)throw bad("Insufficient loyalty points");
        Long id=jdbc.queryForObject(StoreOperationsRepository.Query.Q021,Long.class,req.customerKey,blank(req.customerName)?req.customerKey:req.customerName,type,delta,req.referenceNo,req.note);
        audit("LOYALTY_"+type,"LOYALTY",req.customerKey,Map.of("points",delta,"balance",current+delta));
        return Map.of("success",true,"id",id,"customerKey",req.customerKey,"pointsChange",delta,"balance",current+delta);
    }

    private List<Map<String,Object>> listRecords(String module){
        return jdbc.query(StoreOperationsRepository.Query.Q022,(rs,n)->{
            try {Map<String,Object>m=new LinkedHashMap<>();m.put("id",rs.getString(1));m.put("data",mapper.readTree(rs.getString(2)));return m;}
            catch(Exception e){throw new IllegalStateException(e);}
        },module);
    }
    private Map<String,Object> saveRecord(String module,String key,JsonNode data){
        try{
            String json=mapper.writeValueAsString(data);
            jdbc.update(StoreOperationsRepository.Query.Q023,UUID.randomUUID().toString(),module,key,json);
            return Map.of("success",true,"id",key,"data",data);
        }catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Could not save "+module+" record",e);}
    }
    private Product product(String id){
        List<Product> rows=jdbc.query(StoreOperationsRepository.Query.Q024,(rs,n)->{
            try{JsonNode p=mapper.readTree(rs.getString(1));return new Product(p.path("name").asText("Product"),p.path("barcode").asText(""));}catch(Exception e){throw new IllegalStateException(e);}
        },id);
        if(rows.isEmpty())throw bad("Product not found: "+id);
        return rows.get(0);
    }
    private BigDecimal branchQty(String store,String product,boolean lock){
        String sql="SELECT quantity FROM erp_store_inventory WHERE store_code=? AND product_id=?"+(lock?" FOR UPDATE":"");
        List<BigDecimal> rows=jdbc.query(sql,(rs,n)->rs.getBigDecimal(1),store,product);return rows.isEmpty()?BigDecimal.ZERO:rows.get(0);
    }
    private void ensureStore(String code){
        Integer n=jdbc.queryForObject(StoreOperationsRepository.Query.Q025,Integer.class,code);
        if(n==null||n==0)throw bad("Store does not exist: "+code);
    }
    private Map<String,Object> transferHeader(long id,boolean lock){
        String sql="SELECT transfer_no,source_store,destination_store,status FROM erp_stock_transfer WHERE id=?"+(lock?" FOR UPDATE":"");
        List<Map<String,Object>> rows=jdbc.query(sql,(rs,n)->Map.of("transferNo",rs.getString(1),"sourceStore",rs.getString(2),"destinationStore",rs.getString(3),"status",rs.getString(4)),id);
        if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Transfer not found");return rows.get(0);
    }
    private List<Map<String,Object>> transferLines(long id){
        return jdbc.query(StoreOperationsRepository.Query.Q026,
            (rs,n)->Map.of("productId",rs.getString(1),"productName",rs.getString(2),"quantity",rs.getBigDecimal(3)),id);
    }
    private void audit(String action,String entity,String ref,Map<String,Object> details){
        try{jdbc.update(StoreOperationsRepository.Query.Q027,
            action,entity,ref,mapper.writeValueAsString(details));}catch(Exception ignored){}
    }
    private BigDecimal scalarMoney(String sql){BigDecimal n=jdbc.queryForObject(sql,BigDecimal.class);return n==null?BigDecimal.ZERO:n;}
    private Integer scalarInt(String sql){Integer n=jdbc.queryForObject(sql,Integer.class);return n==null?0:n;}
    private static Map<String,Object> inventoryRow(java.sql.ResultSet rs)throws java.sql.SQLException{
        return Map.of("storeCode",rs.getString(1),"productId",rs.getString(2),"productName",rs.getString(3),
            "quantity",rs.getBigDecimal(4),"updatedAt",rs.getTimestamp(5).toInstant().toString());
    }
    private static Map<String,Object> movementRow(java.sql.ResultSet rs)throws java.sql.SQLException{
        Map<String,Object>m=new LinkedHashMap<>();m.put("id",rs.getLong(1));m.put("storeCode",rs.getString(2));m.put("productId",rs.getString(3));
        m.put("productName",rs.getString(4));m.put("movementType",rs.getString(5));m.put("quantity",rs.getBigDecimal(6));
        m.put("referenceNo",rs.getString(7));m.put("note",rs.getString(8));m.put("createdAt",rs.getTimestamp(9).toInstant().toString());return m;
    }
    private static String text(JsonNode node,String key){return node.path(key).asText("").trim();}
    private static boolean blank(String s){return s==null||s.isBlank();}
    private static ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
    private record Product(String name,String barcode){}
    
    
    
    
    
}
