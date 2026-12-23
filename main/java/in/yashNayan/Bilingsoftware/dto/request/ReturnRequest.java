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
public class ReturnRequest{public String invoiceNo;public String customerId;public String reason;public String refundMethod;public List<ReturnItem> items;}
