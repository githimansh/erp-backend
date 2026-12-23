package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.PurchaseOrderEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrderEntity, Long> {
    List<PurchaseOrderEntity> findAllByOrderByCreatedAtDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select purchase from PurchaseOrderEntity purchase where purchase.id = :id")
    Optional<PurchaseOrderEntity> findForUpdate(@Param("id") Long id);
}
