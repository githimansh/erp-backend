package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.GstTaxInvoiceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GstTaxInvoiceRepository extends JpaRepository<GstTaxInvoiceEntity, Long> {
}
