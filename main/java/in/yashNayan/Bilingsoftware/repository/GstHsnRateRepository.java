package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.GstHsnRateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GstHsnRateRepository extends JpaRepository<GstHsnRateEntity, String> {
}
