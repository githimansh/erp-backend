package in.yashNayan.Bilingsoftware.service.impl;

import in.yashNayan.Bilingsoftware.entity.StoredFile;
import in.yashNayan.Bilingsoftware.repository.StoredFileRepository;
import in.yashNayan.Bilingsoftware.service.FileUploadService;
import java.io.IOException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class FileUploadServiceImpl implements FileUploadService {
    private final StoredFileRepository storedFileRepository;

    @Override
    public String uploadFile(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is required");
        try {
            String id = UUID.randomUUID().toString();
            String name = file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename();
            String type = file.getContentType() == null ? "application/octet-stream" : file.getContentType();
            storedFileRepository.save(new StoredFile(id, name, type, file.getBytes()));
            return "/api/v1.0/files/" + id;
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read uploaded file", ex);
        }
    }

    @Override
    public boolean deleteFile(String fileUrl) {
        String id = fileUrl.substring(fileUrl.lastIndexOf('/') + 1);
        if (!storedFileRepository.existsById(id)) return false;
        storedFileRepository.deleteById(id);
        return true;
    }
}
