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
public class ExpenseRequest {public LocalDate date;public String category;public String description;public BigDecimal amount;public String paymentMethod;public String referenceNo;}
