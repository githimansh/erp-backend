package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.StockMovementEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StockMovementRepository extends JpaRepository<StockMovementEntity, Long> {
}
