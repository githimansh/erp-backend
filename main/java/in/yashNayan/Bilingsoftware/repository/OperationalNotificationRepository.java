package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.OperationalNotificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OperationalNotificationRepository extends JpaRepository<OperationalNotificationEntity, Long> {
}
