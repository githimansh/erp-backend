package in.yashNayan.Bilingsoftware.entity;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(name = "erp_phase9_backup")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemBackupEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "backup_name", length = 180, nullable = false)
    private String backupName;

    @Column(name = "created_by", length = 180, nullable = false)
    private String createdBy;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "snapshot_data", columnDefinition = "jsonb")
    private JsonNode snapshotData;

    @Column(name = "table_count", nullable = false)
    private Integer tableCount;

    @Column(name = "record_count", nullable = false)
    private Long recordCount;

    @Column(name = "backup_size_bytes", nullable = false)
    private Long backupSizeBytes;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

}
