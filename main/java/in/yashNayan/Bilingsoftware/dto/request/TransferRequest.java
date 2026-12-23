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
public class TransferRequest{public String sourceStore;public String destinationStore;public String note;public List<TransferItem>items;}
