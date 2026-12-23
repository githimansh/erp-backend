package in.yashNayan.Bilingsoftware.repository;

import in.yashNayan.Bilingsoftware.entity.StoredFile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoredFileRepository extends JpaRepository<StoredFile, String> {}
