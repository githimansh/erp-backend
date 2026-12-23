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
@Table(name = "sales_return")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SalesReturnEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "return_no", length = 80, nullable = false)
    private String returnNo;

    @Column(name = "invoice_no", length = 80, nullable = false)
    private String invoiceNo;

    @Column(name = "customer_name", length = 180, nullable = false)
    private String customerName;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "refund_method", length = 30, nullable = false)
    private String refundMethod;

    @Column(name = "refund_amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal refundAmount;

    @Column(name = "status", length = 24, nullable = false)
    private String status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "items_payload", columnDefinition = "jsonb")
    private JsonNode itemsPayload;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

}
