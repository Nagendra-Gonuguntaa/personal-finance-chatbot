package dev.billchat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.stereotype.Component;

/** Gets the text out of a bill of any accepted type, with account numbers masked. */
@Component
public class BillTextReader {

    private static final int HEADER_AREA = 1024;
    private static final long MAX_BYTES = 10 * 1024 * 1024;
    static final String TOO_BIG = "That file is over 10 MB, which is too big for a bill.";

    private final PdfTextReader pdfReader;
    private final JpegTextReader jpegReader;
    private final AccountMasker masker;

    public BillTextReader(PdfTextReader pdfReader, JpegTextReader jpegReader, AccountMasker masker) {
        this.pdfReader = pdfReader;
        this.jpegReader = jpegReader;
        this.masker = masker;
    }

    public String read(Path file) {
        return read(load(file));
    }

    public String read(byte[] bytes) {
        if (bytes.length > MAX_BYTES) {
            throw new BillFileException(TOO_BIG);
        }
        // Checks the content and not the name, because anyone can rename a file to end in .pdf.
        if (looksLikePdf(bytes)) {
            return masker.mask(pdfReader.read(bytes));
        }
        if (looksLikeJpeg(bytes)) {
            return masker.mask(jpegReader.read(bytes));
        }
        throw new BillFileException("I can only read bills that are PDF or JPEG files.");
    }

    private static byte[] load(Path file) {
        if (!Files.isRegularFile(file)) {
            throw new BillFileException("I can't find a file at " + file + ".");
        }
        try {
            if (Files.size(file) > MAX_BYTES) {
                throw new BillFileException(TOO_BIG);
            }
            return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new BillFileException("I couldn't open that file.");
        }
    }

    private static boolean looksLikePdf(byte[] bytes) {
        int length = Math.min(bytes.length, HEADER_AREA);
        return new String(bytes, 0, length, StandardCharsets.ISO_8859_1).contains("%PDF-");
    }

    private static boolean looksLikeJpeg(byte[] bytes) {
        return bytes.length > 2 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF;
    }
}
