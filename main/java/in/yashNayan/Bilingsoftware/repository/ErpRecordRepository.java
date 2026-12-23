package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.ErpRecordEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ErpRecordRepository extends JpaRepository<ErpRecordEntity, String> {
    List<ErpRecordEntity> findAllByModuleKeyOrderByUpdatedAtDesc(String moduleKey);
    Optional<ErpRecordEntity> findByModuleKeyAndRecordKey(String moduleKey, String recordKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select record from ErpRecordEntity record where record.moduleKey = :module and record.recordKey = :recordKey")
    Optional<ErpRecordEntity> findForUpdate(@Param("module") String module, @Param("recordKey") String recordKey);

    long deleteByModuleKeyAndRecordKey(String moduleKey, String recordKey);
}
