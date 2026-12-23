package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.SupplierLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface SupplierLedgerRepository extends JpaRepository<SupplierLedgerEntity, Long> {
    List<SupplierLedgerEntity> findAllBySupplierIdOrderByCreatedAtDesc(String supplierId);
    List<SupplierLedgerEntity> findTop500ByOrderByCreatedAtDesc();
}
