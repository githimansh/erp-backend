package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.StoreInventoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StoreInventoryRepository extends JpaRepository<StoreInventoryEntity, Long> {
}
