package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.BankStatementLineEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BankStatementLineRepository extends JpaRepository<BankStatementLineEntity, Long> {
}
