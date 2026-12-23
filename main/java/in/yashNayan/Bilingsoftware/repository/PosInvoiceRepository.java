package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.PosInvoiceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface PosInvoiceRepository extends JpaRepository<PosInvoiceEntity, Long> {
    List<PosInvoiceEntity> findAllByOrderByCreatedAtDesc();
    List<PosInvoiceEntity> findAllByInvoiceNoStartingWithOrderByInvoiceNoDesc(String prefix);
}

