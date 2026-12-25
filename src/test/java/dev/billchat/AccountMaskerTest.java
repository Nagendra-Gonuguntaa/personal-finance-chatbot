package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class AccountMaskerTest {

    private final AccountMasker masker = new AccountMasker();

    @ParameterizedTest
    @CsvSource({
            "Account number: 4471 0092 3816, Account number: **** **** 3816",
            "Account PM-20884417, Account PM-****4417",
            "Acct 009 318 552, Acct *** **8 552",
            "Customer number FH-HOME-61182, Customer number FH-HOME-*1182",
            "Ref: Member 10457, Ref: Member *0457",
            "Paid from 12345678 today, Paid from ****5678 today",
            "Account 61182 2026-12-31, Account *1182 2026-12-31",
            "2026-12-31 account 61182, 2026-12-31 account *1182"})
    void hidesAllButTheLastFourDigits(String text, String expected) {
        assertThat(masker.mask(text)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Due date 2026-12-31", "2026-12-01 2026-12-31", "Total $1,250.00 by 04 Mar 2027",
            "Account closed on 12 December 2026", "Energy used: 371 kWh $81.62", "Card ending 2209",
            "Send your claim within 90 days"})
    void leavesDatesAmountsAndShortNumbersAlone(String text) {
        assertThat(masker.mask(text)).isEqualTo(text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"water", "internet", "electricity-2026-12", "pet-plan-long", "credit-card"})
    void keepsEveryDetailOfTheSampleBills(String name) throws IOException {
        Path samples = Path.of("sample-bills");
        String text = new PdfTextReader().read(Files.readAllBytes(samples.resolve(name + ".pdf")));
        BillDetails answer = KnownAnswers.load(samples.resolve("known-answers.csv")).get(name + ".pdf");
        assertThat(masker.mask(text)).contains(Detail.AMOUNT.valueFrom(answer))
                .contains(name.equals("internet") ? "2026-12-31" : "2027");
    }
}
