package dev.billchat;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Component;

/**
 * Gets the text out of a photo of a bill, or explains why it can't. A photo holds no text, only coloured dots, so the
 * AI model has to look at it. After this step a photo is handled exactly like a PDF.
 */
@Component
public class JpegTextReader {

    static final String UNREADABLE = "I can't read that photo clearly. Please take another one: lay the bill flat in "
            + "good light, fill the frame with it and hold the phone still.";

    private final BillAi ai;

    public JpegTextReader(BillAi ai) {
        this.ai = ai;
    }

    public String read(byte[] jpeg) {
        checkItOpens(jpeg);
        PhotoText photo = ai.readPhoto(jpeg);
        if (photo == null || !photo.readable() || photo.text() == null || photo.text().isBlank()) {
            throw new BillFileException(UNREADABLE);
        }
        return photo.text().strip();
    }

    /** A damaged file is found here, before it is sent anywhere. */
    private static void checkItOpens(byte[] jpeg) {
        try {
            if (ImageIO.read(new ByteArrayInputStream(jpeg)) != null) {
                return;
            }
        } catch (IOException e) {
            // Falls through to the same message.
        }
        throw new BillFileException("That JPEG is damaged, so I couldn't read it.");
    }
}
