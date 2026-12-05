package com.g4.msmdpclinique.integration.minio;

import com.g4.msmdpclinique.config.MdpProperties;
import com.g4.msmdpclinique.web.NotFoundException;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.MinioClient;
import io.minio.errors.ErrorResponseException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import java.io.InputStream;

/** Server-side MinIO file streaming (conventions.md §7). */
@Service
public class MinioStorageService {

    private final MinioClient minio;
    private final String bucket;

    public MinioStorageService(MinioClient minio, MdpProperties properties) {
        this.minio = minio;
        this.bucket = properties.minio().bucket();
    }

    public StoredFile open(String storageKey) {
        try {
            GetObjectResponse response = minio.getObject(GetObjectArgs.builder()
                    .bucket(bucket)
                    .object(storageKey)
                    .build());
            String contentType = response.headers().get("Content-Type");
            if (contentType == null || contentType.isBlank()) {
                contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
            }
            return new StoredFile(response, contentType);
        } catch (ErrorResponseException e) {
            if ("NoSuchKey".equals(e.errorResponse().code()) || e.response().code() == 404) {
                throw new NotFoundException("Fichier introuvable : " + storageKey);
            }
            throw new IllegalStateException("Erreur MinIO lors de la lecture de " + storageKey, e);
        } catch (Exception e) {
            throw new IllegalStateException("Impossible de lire le fichier depuis MinIO : " + storageKey, e);
        }
    }

    public record StoredFile(InputStream stream, String contentType) {
    }
}
