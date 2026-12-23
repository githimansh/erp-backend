package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.StockTransferEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StockTransferRepository extends JpaRepository<StockTransferEntity, Long> {
}
