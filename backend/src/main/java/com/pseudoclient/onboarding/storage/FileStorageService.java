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
import java.util.Arrays;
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
    private static final byte[] PDF_SIGNATURE = "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    private static final byte[] PNG_SIGNATURE = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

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
        return store(sessionId, documentType.name().toLowerCase(Locale.ROOT), file, false);
    }

    public StoredFile store(String sessionId, MultipartFile file) {
        return store(sessionId, "assistant", file, false);
    }

    /**
     * Assistant uploads use the exact AC-25/AC-26 back-end rejection messages and
     * additionally verify the file signature before anything is written to disk.
     */
    public StoredFile storeForAssistant(String sessionId, MultipartFile file) {
        return store(sessionId, "assistant", file, true);
    }

    /** Validates assistant upload rules without writing anything or changing session state. */
    public void validateForAssistant(MultipartFile file) {
        validate(file, true);
    }

    private StoredFile store(String sessionId, String filePrefix, MultipartFile file, boolean assistantErrors) {
        String extension = validate(file, assistantErrors);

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
        return new StoredFile(sanitizeFileName(file.getOriginalFilename()), storedFileName, contentType, file.getSize());
    }

    private String validate(MultipartFile file, boolean assistantErrors) {
        if (file == null || file.isEmpty()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, assistantErrors
                    ? "Assistant rejected unsupported file format."
                    : "Select a non-empty file to upload.");
        }
        if (file.getSize() > maxFileSizeBytes) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, assistantErrors
                    ? "Assistant rejected file exceeding 10 MB."
                    : "Each uploaded file must not exceed 10 MB.");
        }
        String extension = extensionOf(sanitizeFileName(file.getOriginalFilename()));
        String formatMessage = assistantErrors
                ? "Assistant rejected unsupported file format."
                : "Upload files in PDF, JPEG, or PNG format only.";
        if (!ALLOWED_EXTENSIONS.contains(extension) || !isAllowedContentType(file.getContentType())) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, formatMessage);
        }
        if (!hasValidSignature(file, extension)) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, formatMessage);
        }
        return extension;
    }

    public Path storedFilePath(String sessionId, String storedFileName) {
        Path sessionDirectory = sessionDirectory(sessionId);
        Path target = sessionDirectory.resolve(storedFileName == null ? "" : storedFileName).normalize();
        if (!target.startsWith(sessionDirectory)) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "Invalid file name.");
        }
        return target;
    }

    public Path temporaryExtractionDirectory(String sessionId, String uploadId) {
        String safeUploadId = SAFE_SEGMENT.matcher(uploadId == null ? "" : uploadId).replaceAll("");
        if (safeUploadId.isEmpty()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "Invalid onboarding session.");
        }
        return sessionDirectory(sessionId).resolve("extract-" + safeUploadId).normalize();
    }

    /** Removes a session-scoped temporary extraction directory after every outcome. */
    public void deleteTemporaryExtractionDirectory(String sessionId, String uploadId) {
        Path directory = temporaryExtractionDirectory(sessionId, uploadId);
        try {
            if (Files.exists(directory)) {
                try (java.util.stream.Stream<Path> paths = Files.walk(directory)) {
                    paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ignored) {
                            // Best-effort cleanup of temporary extraction artifacts.
                        }
                    });
                }
            }
        } catch (IOException ignored) {
            // Best-effort cleanup of temporary extraction artifacts.
        }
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

    private boolean hasValidSignature(MultipartFile file, String extension) {
        try (InputStream inputStream = file.getInputStream()) {
            byte[] head = inputStream.readNBytes(8);
            return matchesSignature(head, extension);
        } catch (IOException ex) {
            return false;
        }
    }

    private boolean matchesSignature(byte[] head, String extension) {
        return switch (extension) {
            case "pdf" -> startsWith(head, PDF_SIGNATURE);
            case "jpg", "jpeg" -> head.length >= 3
                    && (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8 && (head[2] & 0xFF) == 0xFF;
            case "png" -> startsWith(head, PNG_SIGNATURE);
            default -> false;
        };
    }

    private boolean startsWith(byte[] head, byte[] signature) {
        return head.length >= signature.length
                && Arrays.equals(head, 0, signature.length, signature, 0, signature.length);
    }
}
