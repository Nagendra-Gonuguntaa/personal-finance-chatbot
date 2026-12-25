package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class PdfTextReaderTest {

    private static final Path SAMPLES = Path.of("sample-bills");
    private final PdfTextReader reader = new PdfTextReader();

    @TempDir
    Path temp;

    static Stream<String> sampleFiles() throws IOException {
        return KnownAnswers.load(SAMPLES.resolve("known-answers.csv")).keySet().stream();
    }

    @ParameterizedTest
    @MethodSource("sampleFiles")
    void readsTheBillerAndAmountFromEverySampleBill(String file) throws IOException {
        BillDetails answer = KnownAnswers.load(SAMPLES.resolve("known-answers.csv")).get(file);
        assertThat(reader.read(SAMPLES.resolve(file)))
                .containsIgnoringCase(answer.biller())
                .contains(Detail.AMOUNT.valueFrom(answer));
    }

    @Test
    void refusesAnotherFileTypeEvenWhenItIsNamedPdf() throws IOException {
        Path file = Files.writeString(temp.resolve("bill.pdf"), "just some text");
        assertThatThrownBy(() -> reader.read(file)).isInstanceOf(BillFileException.class)
                .hasMessageContaining("only read PDF");
    }

    @Test
    void explainsADamagedPdf() throws IOException {
        byte[] whole = Files.readAllBytes(SAMPLES.resolve("water.pdf"));
        Path file = Files.write(temp.resolve("cut.pdf"), Arrays.copyOf(whole, 200));
        assertThatThrownBy(() -> reader.read(file)).isInstanceOf(BillFileException.class)
                .hasMessageContaining("damaged");
    }

    @Test
    void explainsAPasswordProtectedPdf() throws IOException {
        Path file = temp.resolve("locked.pdf");
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            document.protect(new StandardProtectionPolicy("owner", "user", new AccessPermission()));
            document.save(file.toFile());
        }
        assertThatThrownBy(() -> reader.read(file)).isInstanceOf(BillFileException.class)
                .hasMessageContaining("password");
    }

    @Test
    void explainsAPdfWithoutText() throws IOException {
        Path file = temp.resolve("scan.pdf");
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            document.save(file.toFile());
        }
        assertThatThrownBy(() -> reader.read(file)).isInstanceOf(BillFileException.class)
                .hasMessageContaining("no text");
    }

    @Test
    void explainsAMissingFile() {
        assertThatThrownBy(() -> reader.read(temp.resolve("nope.pdf"))).isInstanceOf(BillFileException.class)
                .hasMessageContaining("can't find");
    }
}
