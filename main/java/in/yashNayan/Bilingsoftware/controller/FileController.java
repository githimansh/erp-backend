package in.yashNayan.Bilingsoftware.controller;

import in.yashNayan.Bilingsoftware.entity.StoredFile;
import in.yashNayan.Bilingsoftware.repository.StoredFileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequiredArgsConstructor
public class FileController {
    private final StoredFileRepository repository;
    @GetMapping("/files/{id}")
    public ResponseEntity<byte[]> download(@PathVariable String id) {
        StoredFile file = repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));
        MediaType type = MediaType.parseMediaType(file.getContentType());
        return ResponseEntity.ok().contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.getOriginalName().replace("\"", "") + "\"")
                .body(file.getFileData());
    }
}
