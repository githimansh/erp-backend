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
@Table(name = "erp_phase9_audit_event")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemAuditEventEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "username", length = 180, nullable = false)
    private String username;

    @Column(name = "action_type", length = 80, nullable = false)
    private String actionType;

    @Column(name = "http_method", length = 12)
    private String httpMethod;

    @Column(name = "request_path", length = 600)
    private String requestPath;

    @Column(name = "response_status")
    private Integer responseStatus;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(name = "entity_type", length = 80)
    private String entityType;

    @Column(name = "entity_reference", length = 180)
    private String entityReference;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "details", columnDefinition = "jsonb")
    private JsonNode details;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

}
