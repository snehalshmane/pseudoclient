package com.pseudoclient.onboarding.assistant;


import net.sourceforge.tess4j.Tesseract;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;

/** Local Tesseract OCR for JPEG/PNG files and image-only PDF pages. */
@Component
public class OcrTextExtractor implements DocumentTextExtractor {

    private static final int MAX_OCR_PAGES = 5;
    private static final float OCR_DPI = 150f;
    private static final Set<String> SUPPORTED_IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png");

    private final int maxTextCharacters;

    public OcrTextExtractor(OpenRouterProperties properties) {
        this.maxTextCharacters = PdfTextExtractor.maxTextCharacters(properties);
    }

    @Override
    public boolean supports(String extension) {
        return SUPPORTED_IMAGE_EXTENSIONS.contains(extension == null ? "" : extension.toLowerCase(Locale.ROOT));
    }

    @Override
    public ExtractionResult extract(Path file, String extension, Path tempDirectory) {
        String safeExtension = extension == null ? "" : extension.toLowerCase(Locale.ROOT);
        if (!SUPPORTED_IMAGE_EXTENSIONS.contains(safeExtension)) {
            throw new IllegalStateException("Unsupported OCR file format.");
        }
        try {
            Path images = PdfTextExtractor.createTempDirectory(tempDirectory, "images");
            Path copy = images.resolve("ocr-input." + safeExtension);
            Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
            String text = runTesseract(copy);
            return toResult(text, "tesseract-image");
        } catch (IOException | net.sourceforge.tess4j.TesseractException | RuntimeException | LinkageError ex) {
            throw new IllegalStateException("Unable to run OCR on the uploaded image.", ex);
        }
    }

    /** Renders scanned PDF pages locally and runs Tesseract on each rendered page. */
    public ExtractionResult renderAndOcrPdf(Path pdfFile, Path tempDirectory, int maxCharacters) {
        try {
            Path images = PdfTextExtractor.createTempDirectory(tempDirectory, "pages");
            StringBuilder combined = new StringBuilder();
            try (PDDocument document = org.apache.pdfbox.Loader.loadPDF(pdfFile.toFile())) {
                PDFRenderer renderer = new PDFRenderer(document);
                int pages = Math.min(document.getNumberOfPages(), MAX_OCR_PAGES);
                for (int page = 0; page < pages && combined.length() < maxCharacters; page++) {
                    BufferedImage image = renderer.renderImageWithDPI(page, OCR_DPI, ImageType.RGB);
                    Path pageFile = images.resolve("page-" + page + ".png");
                    ImageIO.write(image, "png", pageFile.toFile());
                    combined.append(runTesseract(pageFile)).append(' ');
                }
            }
            return toResult(combined.toString(), "tesseract-pdf");
        } catch (IOException | net.sourceforge.tess4j.TesseractException | RuntimeException | LinkageError ex) {
            throw new IllegalStateException("Unable to run OCR on the uploaded PDF.", ex);
        }
    }

    private String runTesseract(Path image) throws net.sourceforge.tess4j.TesseractException {
        Tesseract tesseract = new Tesseract();
        tesseract.setLanguage("eng");
        return tesseract.doOCR(image.toFile());
    }

    private ExtractionResult toResult(String rawText, String method) {
        String normalized = DocumentTextExtractor.normalize(rawText, maxTextCharacters);
        return new ExtractionResult(normalized, normalized.replace(" ", "").length() >= 20, method);
    }
}
