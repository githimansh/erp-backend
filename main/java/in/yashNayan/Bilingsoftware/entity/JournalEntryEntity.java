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
@Table(name = "journal_entry")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JournalEntryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "journal_no", length = 100, nullable = false)
    private String journalNo;

    @Column(name = "journal_date", nullable = false)
    private LocalDate journalDate;

    @Column(name = "memo", length = 500)
    private String memo;

    @Column(name = "total_debit", precision = 16, scale = 2, nullable = false)
    private BigDecimal totalDebit;

    @Column(name = "total_credit", precision = 16, scale = 2, nullable = false)
    private BigDecimal totalCredit;

    @Column(name = "source_reference", length = 120)
    private String sourceReference;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

}
