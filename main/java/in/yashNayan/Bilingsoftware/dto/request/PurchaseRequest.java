package in.yashNayan.Bilingsoftware.dto.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.*;
import java.time.*;
import java.util.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseRequest{public String supplierId;public String supplierInvoiceNo;public LocalDate orderDate;public List<PurchaseItem>items;}
