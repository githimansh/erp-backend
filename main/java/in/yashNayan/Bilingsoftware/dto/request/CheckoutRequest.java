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
public class CheckoutRequest {
    public String customerName;
    public String customerPhone;
    public BigDecimal paidAmount;
    public String paymentMethod;
    public BigDecimal discount;
    public Boolean includeGst;
    public List<CheckoutItem> items;
}
