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
public class LoyaltyRequest{public String customerKey;public String customerName;public String type;public Long points;public Long adjustment;public String referenceNo;public String note;}
