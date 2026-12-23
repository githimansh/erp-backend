package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.LoyaltyLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface LoyaltyLedgerRepository extends JpaRepository<LoyaltyLedgerEntity, Long> {
}
