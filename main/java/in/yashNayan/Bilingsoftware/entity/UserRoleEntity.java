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
@Table(name = "erp_user_role")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserRoleEntity {
    @Id
    @Column(name = "username", length = 180)
    private String username;

    @Column(name = "role_code", length = 50, nullable = false)
    private String roleCode;

    @Column(name = "store_code", length = 40)
    private String storeCode;

    @Column(name = "active", nullable = false)
    private Boolean active;

    @Column(name = "assigned_at", nullable = false)
    private OffsetDateTime assignedAt;

}
