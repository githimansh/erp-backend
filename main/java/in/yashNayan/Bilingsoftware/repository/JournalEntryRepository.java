package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.JournalEntryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface JournalEntryRepository extends JpaRepository<JournalEntryEntity, Long> {
    boolean existsBySourceReference(String sourceReference);
}
