package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.StockLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface StockLedgerRepository extends JpaRepository<StockLedgerEntity, Long> {
    List<StockLedgerEntity> findTop500ByOrderByCreatedAtDesc();
}
