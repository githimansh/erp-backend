package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.GstCreditDebitNoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GstCreditDebitNoteRepository extends JpaRepository<GstCreditDebitNoteEntity, Long> {
}
