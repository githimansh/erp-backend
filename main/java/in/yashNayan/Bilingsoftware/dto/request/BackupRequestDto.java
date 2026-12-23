package in.yashNayan.Bilingsoftware.dto.request;

import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackupRequestDto {
    @Size(max = 90, message = "Backup name must not exceed 90 characters")
    private String backupName;
}
