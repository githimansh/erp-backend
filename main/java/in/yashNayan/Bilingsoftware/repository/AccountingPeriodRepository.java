package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.AccountingPeriodEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;

@Repository
public interface AccountingPeriodRepository extends JpaRepository<AccountingPeriodEntity, Long> {
    boolean existsByStatusAndPeriodStartLessThanEqualAndPeriodEndGreaterThanEqual(
            String status, LocalDate dateWithinStart, LocalDate dateWithinEnd);
}
