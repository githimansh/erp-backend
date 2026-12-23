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
@Table(name = "gst_tax_invoice")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GstTaxInvoiceEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "invoice_no", length = 80, nullable = false)
    private String invoiceNo;

    @Column(name = "seller_gstin", length = 20)
    private String sellerGstin;

    @Column(name = "buyer_gstin", length = 20)
    private String buyerGstin;

    @Column(name = "place_of_supply", length = 120)
    private String placeOfSupply;

    @Column(name = "supply_type", length = 12, nullable = false)
    private String supplyType;

    @Column(name = "taxable_value", precision = 14, scale = 2, nullable = false)
    private BigDecimal taxableValue;

    @Column(name = "cgst", precision = 14, scale = 2, nullable = false)
    private BigDecimal cgst;

    @Column(name = "sgst", precision = 14, scale = 2, nullable = false)
    private BigDecimal sgst;

    @Column(name = "igst", precision = 14, scale = 2, nullable = false)
    private BigDecimal igst;

    @Column(name = "total_tax", precision = 14, scale = 2, nullable = false)
    private BigDecimal totalTax;

    @Column(name = "invoice_total", precision = 14, scale = 2, nullable = false)
    private BigDecimal invoiceTotal;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", columnDefinition = "jsonb")
    private JsonNode payload;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

}
