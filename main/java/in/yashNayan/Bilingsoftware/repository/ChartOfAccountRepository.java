package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.ChartOfAccountEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ChartOfAccountRepository extends JpaRepository<ChartOfAccountEntity, String> {
}
