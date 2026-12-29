package com.pseudoclient.onboarding.storage;

import com.pseudoclient.onboarding.config.OnboardingProperties;
import com.pseudoclient.onboarding.domain.DocumentType;
import com.pseudoclient.onboarding.exception.OnboardingException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Local filesystem storage for supporting documents. Files are kept outside the
 * database under {@code pseudoclient.storage.upload-dir}.
 */
@Service
public class FileStorageService {

    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "jpg", "jpeg", "png");
    private static final Map<String, String> EXTENSION_CONTENT_TYPES = Map.of(
            "pdf", "application/pdf",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png"
    );
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf", "image/jpeg", "image/jpg", "image/png", "application/octet-stream"
    );
    private static final Pattern SAFE_SEGMENT = Pattern.compile("[^a-zA-Z0-9_-]");

    private final Path baseDirectory;
    private final long maxFileSizeBytes;

    public FileStorageService(OnboardingProperties properties) {
        String configuredDir = properties.storage() == null || properties.storage().uploadDir() == null
                ? "./data/uploads"
                : properties.storage().uploadDir();
        this.baseDirectory = Paths.get(configuredDir).toAbsolutePath().normalize();
        this.maxFileSizeBytes = properties.storage() == null || properties.storage().maxFileSizeBytes() <= 0
                ? MAX_FILE_SIZE_BYTES
                : properties.storage().maxFileSizeBytes();
    }

    public StoredFile store(String sessionId, DocumentType documentType, MultipartFile file) {
        return store(sessionId, documentType.name().toLowerCase(Locale.ROOT), file);
    }

    public StoredFile store(String sessionId, MultipartFile file) {
        return store(sessionId, "assistant", file);
    }

    private StoredFile store(String sessionId, String filePrefix, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "Select a non-empty file to upload.");
        }
        if (file.getSize() > maxFileSizeBytes) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "Each uploaded file must not exceed 10 MB.");
        }

        String originalFileName = sanitizeFileName(file.getOriginalFilename());
        String extension = extensionOf(originalFileName);
        if (!ALLOWED_EXTENSIONS.contains(extension) || !isAllowedContentType(file.getContentType())) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "Upload files in PDF, JPEG, or PNG format only.");
        }

        String storedFileName = filePrefix + "-" + UUID.randomUUID() + "." + extension;
        Path sessionDirectory = sessionDirectory(sessionId);
        Path target = sessionDirectory.resolve(storedFileName).normalize();
        if (!target.startsWith(sessionDirectory)) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "Invalid file name.");
        }

        try {
            Files.createDirectories(sessionDirectory);
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new OnboardingException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to store the uploaded document. Please retry.");
        }

        String contentType = file.getContentType();
        if (contentType == null || contentType.isBlank() || contentType.equals("application/octet-stream")) {
            contentType = EXTENSION_CONTENT_TYPES.get(extension);
        }
        return new StoredFile(originalFileName, storedFileName, contentType, file.getSize());
    }

    public void delete(String sessionId, String storedFileName) {
        if (storedFileName == null || storedFileName.isBlank()) {
            return;
        }
        Path sessionDirectory = sessionDirectory(sessionId);
        Path target = sessionDirectory.resolve(storedFileName).normalize();
        if (!target.startsWith(sessionDirectory)) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException ignored) {
            // Old file cleanup is best-effort; the replacement has already been stored.
        }
    }

    public void deleteSessionFiles(String sessionId) {
        Path sessionDirectory = sessionDirectory(sessionId);
        try {
            if (Files.exists(sessionDirectory)) {
                try (java.util.stream.Stream<Path> paths = Files.walk(sessionDirectory)) {
                    paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ignored) {
                            throw new java.io.UncheckedIOException(
                                    "Unable to delete session uploaded files.",
                                    new IOException("Unable to delete " + path));
                        }
                    });
                }
            }
        } catch (IOException ignored) {
            throw new OnboardingException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to discard uploaded documents. Please retry.");
        } catch (java.io.UncheckedIOException ex) {
            throw new OnboardingException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to discard uploaded documents. Please retry.");
        }
    }

    public Path baseDirectory() {
        return baseDirectory;
    }

    private Path sessionDirectory(String sessionId) {
        String safeSessionId = SAFE_SEGMENT.matcher(sessionId == null ? "" : sessionId).replaceAll("");
        if (safeSessionId.isEmpty()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "Invalid onboarding session.");
        }
        return baseDirectory.resolve(safeSessionId).normalize();
    }

    private String sanitizeFileName(String originalFileName) {
        if (originalFileName == null || originalFileName.isBlank()) {
            return "upload";
        }
        String normalized = originalFileName.replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        String name = slash >= 0 ? normalized.substring(slash + 1) : normalized;
        name = name.replaceAll("[\\r\\n\\t]", "").trim();
        return name.isEmpty() ? "upload" : name;
    }

    private String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private boolean isAllowedContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return true;
        }
        String normalized = contentType.toLowerCase(Locale.ROOT);
        int semicolon = normalized.indexOf(';');
        if (semicolon >= 0) {
            normalized = normalized.substring(0, semicolon).trim();
        }
        return ALLOWED_CONTENT_TYPES.contains(normalized);
    }
}
