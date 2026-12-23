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
@Table(name = "gst_credit_debit_note")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GstCreditDebitNoteEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "note_no", length = 100, nullable = false)
    private String noteNo;

    @Column(name = "note_type", length = 12, nullable = false)
    private String noteType;

    @Column(name = "invoice_no", length = 80, nullable = false)
    private String invoiceNo;

    @Column(name = "note_date", nullable = false)
    private LocalDate noteDate;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "taxable_value", precision = 14, scale = 2, nullable = false)
    private BigDecimal taxableValue;

    @Column(name = "tax_amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal taxAmount;

    @Column(name = "total_amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal totalAmount;

    @Column(name = "status", length = 20, nullable = false)
    private String status;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

}
