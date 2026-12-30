package com.pseudoclient.onboarding.assistant;


import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Reads selectable text locally with Apache PDFBox; delegates scanned PDFs to OCR. */
@Component
public class PdfTextExtractor implements DocumentTextExtractor {

    private static final int MAX_PAGES = 10;
    private static final int MIN_USEFUL_TEXT_CHARACTERS = 20;

    private final OcrTextExtractor ocrTextExtractor;
    private final int maxTextCharacters;

    public PdfTextExtractor(OcrTextExtractor ocrTextExtractor, OpenRouterProperties properties) {
        this.ocrTextExtractor = ocrTextExtractor;
        this.maxTextCharacters = maxTextCharacters(properties);
    }

    @Override
    public boolean supports(String extension) {
        return "pdf".equalsIgnoreCase(extension);
    }

    @Override
    public ExtractionResult extract(Path file, String extension, Path tempDirectory) {
        try (PDDocument document = Loader.loadPDF(file.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(1);
            stripper.setEndPage(Math.min(document.getNumberOfPages(), MAX_PAGES));
            String text = DocumentTextExtractor.normalize(stripper.getText(document), maxTextCharacters);
            if (text.replace(" ", "").length() >= MIN_USEFUL_TEXT_CHARACTERS) {
                return new ExtractionResult(text, true, "pdfbox");
            }
            return ocrTextExtractor.renderAndOcrPdf(file, tempDirectory, maxTextCharacters);
        } catch (IOException | RuntimeException ex) {
            // Malformed or encrypted PDFs are reported as an extraction system failure.
            throw new IllegalStateException("Unable to extract text from PDF document.", ex);
        }
    }

    static int maxTextCharacters(OpenRouterProperties properties) {
        if (properties == null || properties.maxTextCharacters() <= 0) {
            return 12000;
        }
        return properties.maxTextCharacters();
    }

    public static String extensionOf(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        return dot < 0 || dot == fileName.length() - 1
                ? ""
                : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    static Path createTempDirectory(Path tempDirectory, String name) throws IOException {
        Files.createDirectories(tempDirectory);
        return Files.createDirectories(tempDirectory.resolve(name));
    }
}
