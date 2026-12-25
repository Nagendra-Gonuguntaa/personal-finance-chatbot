package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BillTextReaderTest {

    private static final Path PHOTO = Path.of("sample-bills/photos/dentist.jpg");
    private final BillAi ai = mock(BillAi.class);
    private final BillTextReader reader =
            new BillTextReader(new PdfTextReader(), new JpegTextReader(ai), new AccountMasker());

    @TempDir
    Path temp;

    @Test
    void readsAPdfWithoutTheAiAndMasksTheAccountNumber() {
        assertThat(reader.read(Path.of("sample-bills/water.pdf"))).contains("Clearbrook", "552")
                .doesNotContain("009 318 552");
        verify(ai, never()).readPhoto(any());
    }

    @Test
    void readsAPhotoWithTheAiAndMasksTheAccountNumber() {
        given(ai.readPhoto(any())).willReturn(new PhotoText(true, "Willowmere Dental\nAccount number: WD-55120"));
        assertThat(reader.read(PHOTO)).isEqualTo("Willowmere Dental\nAccount number: WD-*5120");
    }

    @Test
    void goesByTheContentAndNotTheName() throws IOException {
        given(ai.readPhoto(any())).willReturn(new PhotoText(true, "a bill"));
        assertThat(reader.read(Files.copy(PHOTO, temp.resolve("photo.pdf")))).isEqualTo("a bill");
    }

    @Test
    void asksForABetterPhotoWhenItCannotBeRead() {
        given(ai.readPhoto(any())).willReturn(new PhotoText(false, "half a gu"));
        assertThatThrownBy(() -> reader.read(PHOTO)).isInstanceOf(BillFileException.class)
                .hasMessage(JpegTextReader.UNREADABLE);
    }

    @Test
    void refusesADamagedPhotoWithoutSendingIt() throws IOException {
        Path file = Files.write(temp.resolve("cut.jpg"), Arrays.copyOf(Files.readAllBytes(PHOTO), 100));
        assertThatThrownBy(() -> reader.read(file)).isInstanceOf(BillFileException.class)
                .hasMessageContaining("damaged");
        verify(ai, never()).readPhoto(any());
    }

    @Test
    void saysWhichFileTypesAreAccepted() throws IOException {
        Path file = Files.writeString(temp.resolve("bill.pdf"), "just some text");
        assertThatThrownBy(() -> reader.read(file)).isInstanceOf(BillFileException.class)
                .hasMessageContaining("PDF or JPEG");
    }

    @Test
    void refusesAFileThatIsTooBig() {
        assertThatThrownBy(() -> reader.read(new byte[10 * 1024 * 1024 + 1])).isInstanceOf(BillFileException.class)
                .hasMessage(BillTextReader.TOO_BIG);
    }

    @Test
    void explainsAMissingFile() {
        assertThatThrownBy(() -> reader.read(temp.resolve("nope.pdf"))).isInstanceOf(BillFileException.class)
                .hasMessageContaining("can't find");
    }
}
