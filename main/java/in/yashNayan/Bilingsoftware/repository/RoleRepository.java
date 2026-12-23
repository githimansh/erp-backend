package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.RoleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RoleRepository extends JpaRepository<RoleEntity, String> {
}
