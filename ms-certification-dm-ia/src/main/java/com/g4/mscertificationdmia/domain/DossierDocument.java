package com.g4.mscertificationdmia.domain;

import com.g4.mscertificationdmia.storage.StoredObject;
import jakarta.persistence.*;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "dossier_document")
public class DossierDocument implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "dossier_id", nullable = false)
    private UUID dossierId;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false)
    private DocType docType;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(nullable = false)
    private String sha256;

    @Column(name = "storage_key", nullable = false)
    private String storageKey;

    @Column(name = "uploaded_by_uid", nullable = false)
    private String uploadedByUid;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Transient
    private boolean newEntity;

    protected DossierDocument() {}

    public static DossierDocument create(UUID id, UUID dossierId, DocType docType, String fileName,
                                         String contentType, StoredObject stored, String uploadedByUid) {
        var d = new DossierDocument();
        d.id = id;
        d.dossierId = dossierId;
        d.docType = docType;
        d.fileName = fileName;
        d.contentType = contentType;
        d.sizeBytes = stored.sizeBytes();
        d.sha256 = stored.sha256();
        d.storageKey = stored.storageKey();
        d.uploadedByUid = uploadedByUid;
        d.uploadedAt = Instant.now();
        d.newEntity = true;
        return d;
    }

    public void markDeleted() {
        this.deletedAt = Instant.now();
    }

    @PostPersist
    @PostLoad
    void markNotNew() {
        this.newEntity = false;
    }

    @Override public UUID getId() { return id; }
    @Override public boolean isNew() { return newEntity; }

    public UUID getDossierId() { return dossierId; }
    public DocType getDocType() { return docType; }
    public String getFileName() { return fileName; }
    public String getContentType() { return contentType; }
    public long getSizeBytes() { return sizeBytes; }
    public String getSha256() { return sha256; }
    public String getStorageKey() { return storageKey; }
    public String getUploadedByUid() { return uploadedByUid; }
    public Instant getUploadedAt() { return uploadedAt; }
    public Instant getDeletedAt() { return deletedAt; }
}
