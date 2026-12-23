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
@Table(name = "bank_statement_line")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BankStatementLineEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "account_code", length = 60, nullable = false)
    private String accountCode;

    @Column(name = "statement_date", nullable = false)
    private LocalDate statementDate;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "reference_no", length = 120)
    private String referenceNo;

    @Column(name = "amount", precision = 16, scale = 2, nullable = false)
    private BigDecimal amount;

    @Column(name = "matched_journal_id")
    private Long matchedJournalId;

    @Column(name = "match_status", length = 16, nullable = false)
    private String matchStatus;

    @Column(name = "imported_at", nullable = false)
    private OffsetDateTime importedAt;

}
