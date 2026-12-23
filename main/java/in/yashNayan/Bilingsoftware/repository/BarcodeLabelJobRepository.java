package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.BarcodeLabelJobEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BarcodeLabelJobRepository extends JpaRepository<BarcodeLabelJobEntity, Long> {
}
