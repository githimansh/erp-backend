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
@Table(name = "erp_branch_pos_invoice")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BranchPosInvoiceEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "invoice_no", length = 90, nullable = false)
    private String invoiceNo;

    @Column(name = "store_code", length = 40, nullable = false)
    private String storeCode;

    @Column(name = "cashier_username", length = 180, nullable = false)
    private String cashierUsername;

    @Column(name = "customer_name", length = 180, nullable = false)
    private String customerName;

    @Column(name = "customer_key", length = 120)
    private String customerKey;

    @Column(name = "subtotal", precision = 16, scale = 2, nullable = false)
    private BigDecimal subtotal;

    @Column(name = "discount", precision = 16, scale = 2, nullable = false)
    private BigDecimal discount;

    @Column(name = "tax_total", precision = 16, scale = 2, nullable = false)
    private BigDecimal taxTotal;

    @Column(name = "loyalty_redeemed", nullable = false)
    private Long loyaltyRedeemed;

    @Column(name = "grand_total", precision = 16, scale = 2, nullable = false)
    private BigDecimal grandTotal;

    @Column(name = "payment_method", length = 40, nullable = false)
    private String paymentMethod;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "items_payload", columnDefinition = "jsonb")
    private JsonNode itemsPayload;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

}
