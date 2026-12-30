package com.pseudoclient.onboarding.storage;

import com.pseudoclient.onboarding.config.OnboardingProperties;
import com.pseudoclient.onboarding.domain.DocumentType;
import com.pseudoclient.onboarding.exception.OnboardingException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    private FileStorageService storageService;

    @BeforeEach
    void setUp() {
        OnboardingProperties properties = new OnboardingProperties(
                new OnboardingProperties.Storage(tempDir.toString(), 10L * 1024 * 1024),
                new OnboardingProperties.Session(120));
        storageService = new FileStorageService(properties);
    }

    @Test
    void storesAllowedFileUnderSessionDirectory() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "certificate-of-incorporation.pdf", "application/pdf", "%PDF-1.4".getBytes());

        StoredFile stored = storageService.store("session-1", DocumentType.CERTIFICATE_OF_INCORPORATION, file);

        assertThat(stored.originalFileName()).isEqualTo("certificate-of-incorporation.pdf");
        assertThat(stored.storedFileName()).startsWith("certificate_of_incorporation-").endsWith(".pdf");
        assertThat(stored.sizeBytes()).isEqualTo(file.getSize());
        assertThat(Files.exists(tempDir.resolve("session-1").resolve(stored.storedFileName()))).isTrue();
    }

    @Test
    void rejectsUnsupportedFormat() {
        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes());

        assertThatThrownBy(() -> storageService.store("session-1", DocumentType.IDENTITY_DOCUMENT, file))
                .isInstanceOf(OnboardingException.class)
                .hasMessage("Upload files in PDF, JPEG, or PNG format only.");
    }

    @Test
    void rejectsFileOverTenMegabytes() {
        byte[] bytes = new byte[10 * 1024 * 1024 + 1];
        MockMultipartFile file = new MockMultipartFile("file", "large.pdf", "application/pdf", bytes);

        assertThatThrownBy(() -> storageService.store("session-1", DocumentType.IDENTITY_DOCUMENT, file))
                .isInstanceOf(OnboardingException.class)
                .hasMessage("Each uploaded file must not exceed 10 MB.");
    }

    @Test
    void rejectsMismatchedFileSignature() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "certificate.pdf", "application/pdf", "not a pdf".getBytes());

        assertThatThrownBy(() -> storageService.store("session-1", DocumentType.CERTIFICATE_OF_INCORPORATION, file))
                .isInstanceOf(OnboardingException.class)
                .hasMessage("Upload files in PDF, JPEG, or PNG format only.");
    }

    @Test
    void deletesPreviousFileWhenReplaced() {
        byte[] pngSignature = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        MockMultipartFile first = new MockMultipartFile("file", "id.png", "image/png", pngSignature);
        StoredFile stored = storageService.store("session-1", DocumentType.IDENTITY_DOCUMENT, first);

        storageService.delete("session-1", stored.storedFileName());

        assertThat(Files.exists(tempDir.resolve("session-1").resolve(stored.storedFileName()))).isFalse();
    }
}
