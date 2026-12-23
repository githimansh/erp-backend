package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.PermissionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PermissionRepository extends JpaRepository<PermissionEntity, String> {
}
