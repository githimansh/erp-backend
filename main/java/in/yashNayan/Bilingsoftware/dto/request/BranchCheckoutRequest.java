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
public class BranchCheckoutRequest { public String storeCode,customerName,customerKey,paymentMethod; public BigDecimal discount; public Long redeemPoints; public List<BranchCheckoutItem> items; }
