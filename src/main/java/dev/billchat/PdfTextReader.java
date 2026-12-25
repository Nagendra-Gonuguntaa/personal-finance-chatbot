package dev.billchat;

import java.io.IOException;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/** Gets the text out of a PDF, or explains why it can't. */
@Component
public class PdfTextReader {

    public String read(byte[] pdf) {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            PDFTextStripper stripper = new PDFTextStripper();
            // Read by position on the page, so that a label stays next to its value.
            stripper.setSortByPosition(true);
            String text = stripper.getText(document).strip();
            if (text.isEmpty()) {
                throw new BillFileException(
                        "That PDF has no text in it. It may be a scan. Please add it as a JPEG photo instead.");
            }
            return text;
        } catch (InvalidPasswordException e) {
            throw new BillFileException("That PDF is password-protected. Please add a copy without a password.");
        } catch (IOException e) {
            throw new BillFileException("That PDF is damaged, so I couldn't read it.");
        }
    }
}
