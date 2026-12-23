package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.SupplierPaymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface SupplierPaymentRepository extends JpaRepository<SupplierPaymentEntity, Long> {
    List<SupplierPaymentEntity> findAllByOrderByCreatedAtDesc();
}
