package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.StockTransferLineEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StockTransferLineRepository extends JpaRepository<StockTransferLineEntity, Long> {
}
