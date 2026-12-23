package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.SystemBackupEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SystemBackupRepository extends JpaRepository<SystemBackupEntity, Long> {
}
