package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.JournalLineEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface JournalLineRepository extends JpaRepository<JournalLineEntity, Long> {
}
