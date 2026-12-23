package in.yashNayan.Bilingsoftware.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serializable;

@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RolePermissionId implements Serializable {
    @Column(name = "role_code", nullable = false)
    private String roleCode;

    @Column(name = "permission_code", nullable = false)
    private String permissionCode;

}
