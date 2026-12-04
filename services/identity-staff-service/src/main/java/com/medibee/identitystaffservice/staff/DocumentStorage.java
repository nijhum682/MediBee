package com.medibee.identitystaffservice.staff;

import java.util.List;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

/**
 * Bridge implementor interface decoupling staff registration from the underlying
 * document storage backend (local filesystem, object storage, etc.).
 */
public interface DocumentStorage {

    List<StaffDocument> storeAll(UUID staffAccountId, List<MultipartFile> files);
}
