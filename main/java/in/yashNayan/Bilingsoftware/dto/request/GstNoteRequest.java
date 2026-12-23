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
public class GstNoteRequest {public String invoiceNo;public String type;public LocalDate date;public String reason;public BigDecimal taxableValue;public BigDecimal taxAmount;}
