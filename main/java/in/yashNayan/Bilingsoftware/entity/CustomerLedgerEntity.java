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
@Table(name = "customer_ledger")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerLedgerEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "customer_id", length = 120, nullable = false)
    private String customerId;

    @Column(name = "customer_name", length = 240, nullable = false)
    private String customerName;

    @Column(name = "entry_type", length = 32, nullable = false)
    private String entryType;

    @Column(name = "debit", precision = 14, scale = 2, nullable = false)
    private BigDecimal debit;

    @Column(name = "credit", precision = 14, scale = 2, nullable = false)
    private BigDecimal credit;

    @Column(name = "reference_no", length = 100)
    private String referenceNo;

    @Column(name = "payment_method", length = 30)
    private String paymentMethod;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

}
