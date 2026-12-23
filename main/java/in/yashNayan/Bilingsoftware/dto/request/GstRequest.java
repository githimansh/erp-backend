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
public class GstRequest{public String invoiceNo;public String sellerGstin;public String buyerGstin;public String placeOfSupply;public String supplyType;}
