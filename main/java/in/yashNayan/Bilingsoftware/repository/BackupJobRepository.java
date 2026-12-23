package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.BackupJobEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BackupJobRepository extends JpaRepository<BackupJobEntity, Long> {
    List<BackupJobEntity> findTop200ByOrderByIdDesc();
    Optional<BackupJobEntity> findByIdAndStatus(Long id, String status);
    long countByCreatedAtBefore(OffsetDateTime cutoff);
}
