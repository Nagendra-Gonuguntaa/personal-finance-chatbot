package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Tests the steps in order, with stand-ins for the AI, the checker, the lookup and the database. */
@ExtendWith(MockitoExtension.class)
class BillServiceTest {

    private static final BillDetails WATER = new BillDetails("Clearbrook Water", new BigDecimal("131.70"),
            LocalDate.of(2026, 12, 8), LocalDate.of(2027, 1, 8));
    private static final BillDetails GYM =
            new BillDetails("Ironwood Gym", new BigDecimal("39.00"), LocalDate.of(2026, 12, 18), null);

    @Mock BillAi ai;
    @Mock DetailsChecker checker;
    @Mock BillRepository bills;
    @Mock BillLookup lookup;
    private BillService service;

    @BeforeEach
    void setUp() {
        service = new BillService(new PdfTextReader(), ai, checker, bills, lookup, Clock.systemUTC());
    }

    private void theQuestionIsAbout(BillDetails details, Detail detail) {
        Bill bill = new Bill(1, "bill.pdf", details);
        given(bills.findAll()).willReturn(List.of(bill));
        given(ai.route(anyString(), any())).willReturn(new QuestionRoute(details.biller(), detail));
        given(lookup.find(any(), any(), any())).willReturn(Optional.of(bill));
    }

    @Test
    void storesTheCheckedDetailsAndNotTheRawOnes() {
        RawDetails raw = new RawDetails("Clearbrook Water", "131.70", "2026-12-08", "2027-01-08");
        given(ai.readDetails(anyString())).willReturn(raw);
        given(checker.check(any(), anyString())).willReturn(WATER);

        service.add(Path.of("sample-bills/water.pdf"));

        verify(bills).save("water.pdf", WATER);
    }

    @Test
    void namesTheBillTheAnswerCameFrom() {
        theQuestionIsAbout(WATER, Detail.DUE_DATE);
        given(ai.writeAnswer(anyString(), anyString())).willReturn("It's due on 8 January 2027.");
        assertThat(service.answer("When is water due?")).isEqualTo("It's due on 8 January 2027.\n(From bill.pdf)");
    }

    @Test
    void ignoresTheAiWordingWhenItChangesTheDate() {
        theQuestionIsAbout(WATER, Detail.DUE_DATE);
        given(ai.writeAnswer(anyString(), anyString())).willReturn("It's due on 9 January 2027.");
        assertThat(service.answer("When is water due?")).contains("8 January 2027").doesNotContain("9 January");
    }

    @Test
    void saysWhenTheBillDoesNotShowTheDetail() {
        theQuestionIsAbout(GYM, Detail.DUE_DATE);
        assertThat(service.answer("When is the gym due?")).startsWith("Your Ironwood Gym bill doesn't show a due date.");
        verify(ai, never()).writeAnswer(anyString(), anyString());
    }

    @Test
    void saysWhenNoBillFits() {
        given(bills.findAll()).willReturn(List.of(new Bill(1, "bill.pdf", WATER)));
        given(ai.route(anyString(), any())).willReturn(new QuestionRoute("", Detail.DUE_DATE));
        given(lookup.find(any(), any(), any())).willReturn(Optional.empty());
        assertThat(service.answer("When is my car loan due?")).isEqualTo(BillService.NO_BILL);
    }

    @Test
    void saysWhenThereAreNoBillsWithoutCallingTheAi() {
        given(bills.findAll()).willReturn(List.of());
        assertThat(service.answer("When is water due?")).isEqualTo(BillService.NO_BILL);
        verify(ai, never()).route(anyString(), any());
    }

    @Test
    void admitsWhatItCannotAnswerYet() {
        theQuestionIsAbout(WATER, Detail.OTHER);
        assertThat(service.answer("What's the late fee on water?")).isEqualTo(BillService.CANNOT_ANSWER_YET);
    }
}
