package in.yashNayan.Bilingsoftware.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "stored_files")
public class StoredFile {
    @Id
    @Column(length = 36, nullable = false)
    private String id;
    @Column(name = "original_name", nullable = false)
    private String originalName;
    @Column(name = "content_type", nullable = false, length = 150)
    private String contentType;
    @Column(name = "file_data", nullable = false, columnDefinition = "BYTEA")
    private byte[] fileData;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    protected StoredFile() {}
    public StoredFile(String id, String originalName, String contentType, byte[] fileData) {
        this.id=id; this.originalName=originalName; this.contentType=contentType; this.fileData=fileData; this.createdAt=Instant.now();
    }
    public String getId(){return id;}
    public String getOriginalName(){return originalName;}
    public String getContentType(){return contentType;}
    public byte[] getFileData(){return fileData;}
}
