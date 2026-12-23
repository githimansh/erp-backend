package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.BranchPosInvoiceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BranchPosInvoiceRepository extends JpaRepository<BranchPosInvoiceEntity, Long> {
}
