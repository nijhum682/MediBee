package com.medibee.identitystaffservice.staff;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocumentStorageService implements DocumentStorage {

    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/png",
            "image/jpeg"
    );
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".pdf", ".png", ".jpg", ".jpeg");

    private final Path storageRoot;

    public DocumentStorageService(@Value("${medibee.storage.staff-docs-dir:./data/staff-documents}") String rootDir) {
        this.storageRoot = Path.of(rootDir).toAbsolutePath().normalize();
    }

    /**
     * Validates and stores uploaded staff verification documents on disk.
     */
    @Override
    public List<StaffDocument> storeAll(UUID staffAccountId, List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new InvalidDocumentException("At least one verification document is required.");
        }

        List<MultipartFile> nonEmptyFiles = files.stream()
                .filter(file -> file != null && !file.isEmpty())
                .toList();
        if (nonEmptyFiles.isEmpty()) {
            throw new InvalidDocumentException("At least one non-empty verification document is required.");
        }

        Path staffDir = storageRoot.resolve(staffAccountId.toString()).normalize();
        if (!staffDir.startsWith(storageRoot)) {
            throw new InvalidDocumentException("Invalid document storage path.");
        }

        try {
            Files.createDirectories(staffDir);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to initialize staff document directory.", ex);
        }

        List<StaffDocument> savedDocs = new ArrayList<>();
        Instant now = Instant.now();

        for (MultipartFile file : nonEmptyFiles) {
            validateFile(file);
            UUID docId = UUID.randomUUID();
            String originalName = sanitizeFilename(file.getOriginalFilename());
            String storedFilename = docId + "-" + originalName;
            Path target = staffDir.resolve(storedFilename).normalize();
            if (!target.startsWith(staffDir)) {
                throw new InvalidDocumentException("Invalid document filename.");
            }

            try (var in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ex) {
                throw new UncheckedIOException("Failed to store verification document.", ex);
            }

            String contentType = resolveContentType(file, originalName);
            String storageKey = staffAccountId + "/" + storedFilename;
            savedDocs.add(new StaffDocument(
                    docId,
                    staffAccountId,
                    originalName,
                    contentType,
                    file.getSize(),
                    storageKey,
                    now
            ));
        }

        return savedDocs;
    }

    private void validateFile(MultipartFile file) {
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new InvalidDocumentException("Document exceeds the 5 MB size limit.");
        }
        String originalName = sanitizeFilename(file.getOriginalFilename());
        String lowerName = originalName.toLowerCase(Locale.ROOT);
        boolean validExt = ALLOWED_EXTENSIONS.stream().anyMatch(lowerName::endsWith);
        String contentType = file.getContentType();
        boolean validType = contentType != null && ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT));

        if (!validExt && !validType) {
            throw new InvalidDocumentException("Only PDF, PNG, and JPEG documents are supported.");
        }
    }

    private String resolveContentType(MultipartFile file, String originalName) {
        String contentType = file.getContentType();
        if (contentType != null && ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            return contentType.toLowerCase(Locale.ROOT);
        }
        String lower = originalName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        return "image/jpeg";
    }

    private String sanitizeFilename(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "document.pdf";
        }
        String base = Path.of(rawName).getFileName().toString();
        String cleaned = base.replaceAll("[^A-Za-z0-9._-]", "_");
        return cleaned.isBlank() ? "document.pdf" : cleaned;
    }
}
