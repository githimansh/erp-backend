package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.CustomerLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CustomerLedgerRepository extends JpaRepository<CustomerLedgerEntity, Long> {
}
