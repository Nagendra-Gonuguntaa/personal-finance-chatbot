package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class PdfTextReaderTest {

    private static final Path SAMPLES = Path.of("sample-bills");
    private final PdfTextReader reader = new PdfTextReader();

    static Stream<String> sampleFiles() throws IOException {
        return KnownAnswers.load(SAMPLES.resolve("known-answers.csv")).keySet().stream();
    }

    @ParameterizedTest
    @MethodSource("sampleFiles")
    void readsTheBillerAndAmountFromEverySampleBill(String file) throws IOException {
        BillDetails answer = KnownAnswers.load(SAMPLES.resolve("known-answers.csv")).get(file);
        assertThat(reader.read(Files.readAllBytes(SAMPLES.resolve(file))))
                .containsIgnoringCase(answer.biller())
                .contains(Detail.AMOUNT.valueFrom(answer));
    }

    @Test
    void explainsADamagedPdf() throws IOException {
        byte[] whole = Files.readAllBytes(SAMPLES.resolve("water.pdf"));
        assertThatThrownBy(() -> reader.read(Arrays.copyOf(whole, 200))).isInstanceOf(BillFileException.class)
                .hasMessageContaining("damaged");
    }

    @Test
    void explainsAPasswordProtectedPdf() throws IOException {
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            document.protect(new StandardProtectionPolicy("owner", "user", new AccessPermission()));
            document.save(file);
        }
        assertThatThrownBy(() -> reader.read(file.toByteArray())).isInstanceOf(BillFileException.class)
                .hasMessageContaining("password");
    }

    @Test
    void explainsAPdfWithoutText() throws IOException {
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            document.save(file);
        }
        assertThatThrownBy(() -> reader.read(file.toByteArray())).isInstanceOf(BillFileException.class)
                .hasMessageContaining("no text");
    }
}
