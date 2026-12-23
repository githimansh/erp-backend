package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.ExpenseEntryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ExpenseEntryRepository extends JpaRepository<ExpenseEntryEntity, Long> {
}
