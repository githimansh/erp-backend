package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.SalesReturnEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SalesReturnRepository extends JpaRepository<SalesReturnEntity, Long> {
}
