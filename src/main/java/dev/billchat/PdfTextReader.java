package dev.billchat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/** Gets the text out of a PDF, or explains why it can't. */
@Component
public class PdfTextReader {

    private static final int HEADER_AREA = 1024;
    private static final long MAX_BYTES = 10 * 1024 * 1024;

    public String read(Path file) {
        if (!Files.isRegularFile(file)) {
            throw new BillFileException("I can't find a file at " + file + ".");
        }
        try {
            if (Files.size(file) > MAX_BYTES) {
                throw new BillFileException("That file is over 10 MB, which is too big for a bill.");
            }
            byte[] bytes = Files.readAllBytes(file);
            if (!looksLikePdf(bytes)) {
                throw new BillFileException("That isn't a PDF. I can only read PDF bills for now.");
            }
            return textOf(bytes);
        } catch (IOException e) {
            throw new BillFileException("I couldn't open that file.");
        }
    }

    /** Checks the content and not the name, because anyone can rename a file to end in .pdf. */
    private static boolean looksLikePdf(byte[] bytes) {
        int length = Math.min(bytes.length, HEADER_AREA);
        return new String(bytes, 0, length, StandardCharsets.ISO_8859_1).contains("%PDF-");
    }

    private static String textOf(byte[] bytes) {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            // Read by position on the page, so that a label stays next to its value.
            stripper.setSortByPosition(true);
            String text = stripper.getText(document).strip();
            if (text.isEmpty()) {
                throw new BillFileException("That PDF has no text in it. It may be a scan, which I can't read yet.");
            }
            return text;
        } catch (InvalidPasswordException e) {
            throw new BillFileException("That PDF is password-protected. Please add a copy without a password.");
        } catch (IOException e) {
            throw new BillFileException("That PDF is damaged, so I couldn't read it.");
        }
    }
}
