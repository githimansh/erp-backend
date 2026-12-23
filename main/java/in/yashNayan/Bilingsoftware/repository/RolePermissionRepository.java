package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.RolePermissionEntity;
import in.yashNayan.Bilingsoftware.entity.RolePermissionId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RolePermissionRepository extends JpaRepository<RolePermissionEntity, RolePermissionId> {
}
