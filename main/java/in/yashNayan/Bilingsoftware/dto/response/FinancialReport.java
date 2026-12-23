package in.yashNayan.Bilingsoftware.dto.response;

import java.time.*;
import java.util.*;

public record FinancialReport(LocalDate from, LocalDate to, Instant generatedAt,
                              boolean empty, Map<String,List<Map<String,Object>>> sections) {}
