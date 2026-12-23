package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.SalesReturnItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SalesReturnItemRepository extends JpaRepository<SalesReturnItemEntity, Long> {
}
