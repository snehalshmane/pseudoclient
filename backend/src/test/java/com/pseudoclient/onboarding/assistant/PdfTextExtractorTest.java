package com.pseudoclient.onboarding.assistant;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PdfTextExtractorTest {

    @TempDir
    Path tempDir;

    private final OpenRouterProperties properties = new OpenRouterProperties(
            "openai/gpt-4o-mini", "https://openrouter.ai/api/v1", 12000,
            new BigDecimal("0.80"), 5000L, 30000L, new BigDecimal("300.00"),
            null, null, null);

    @Test
    void extractsAndNormalizesSelectablePdfTextWithoutOcr() throws Exception {
        OcrTextExtractor ocr = mock(OcrTextExtractor.class);
        PdfTextExtractor extractor = new PdfTextExtractor(ocr, properties);
        Path pdf = createPdf("Nordic   Freight Holdings B.V.");

        DocumentTextExtractor.ExtractionResult result = extractor.extract(pdf, "pdf", tempDir);

        assertThat(result.readable()).isTrue();
        assertThat(result.method()).isEqualTo("pdfbox");
        assertThat(result.normalizedText()).isEqualTo("Nordic Freight Holdings B.V.");
    }

    @Test
    void fallsBackToOcrForImageOnlyPdf() throws Exception {
        OcrTextExtractor ocr = mock(OcrTextExtractor.class);
        when(ocr.renderAndOcrPdf(any(), any(), anyInt()))
                .thenReturn(new DocumentTextExtractor.ExtractionResult(
                        "Scanned certificate text", true, "tesseract-pdf"));
        PdfTextExtractor extractor = new PdfTextExtractor(ocr, properties);
        Path blankPdf = createPdf("");

        DocumentTextExtractor.ExtractionResult result = extractor.extract(blankPdf, "pdf", tempDir);

        assertThat(result.readable()).isTrue();
        assertThat(result.method()).isEqualTo("tesseract-pdf");
        verify(ocr).renderAndOcrPdf(any(), any(), anyInt());
    }

    @Test
    void boundsNormalizedText() {
        String normalized = DocumentTextExtractor.normalize("A".repeat(50) + "\u0007B", 10);
        assertThat(normalized).isEqualTo("A".repeat(10));
    }

    private Path createPdf(String text) throws Exception {
        Path pdf = tempDir.resolve(text.isEmpty() ? "blank.pdf" : "certificate.pdf");
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            if (!text.isEmpty()) {
                try (PDPageContentStream content = new PDPageContentStream(
                        document, page, PDPageContentStream.AppendMode.APPEND, true)) {
                    content.beginText();
                    content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    content.newLineAtOffset(40, 700);
                    content.showText(text);
                    content.endText();
                }
            }
            document.save(pdf.toFile());
        }
        assertThat(Files.exists(pdf)).isTrue();
        return pdf;
    }
}
