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
    @Mock PassageSearch search;
    private BillService service;

    @BeforeEach
    void setUp() {
        service = new BillService(
                new BillTextReader(new PdfTextReader(), new JpegTextReader(ai), new AccountMasker()),
                ai, checker, bills, lookup, new PeriodChecker(), search, new PassageAnswerChecker(),
                new AllBillsQuestion(), new BillsDue(), Clock.systemUTC());
    }

    private void theQuestionIsAbout(BillDetails details, Detail detail) {
        Bill bill = new Bill(1, "bill.pdf", details);
        given(bills.findAll()).willReturn(List.of(bill));
        given(ai.route(anyString(), any()))
                .willReturn(new QuestionRoute("subject", "", details.biller(), null, detail));
        given(lookup.find(any(), any(), any())).willReturn(Optional.of(bill));
    }

    @Test
    void storesTheCheckedDetailsAndNotTheRawOnes() {
        RawDetails raw = new RawDetails("Clearbrook Water", "131.70", "2026-12-08", "2027-01-08");
        given(ai.readDetails(anyString())).willReturn(raw);
        given(checker.check(any(), anyString())).willReturn(WATER);
        List<Chunk> chunks = List.of(new Chunk(0, "text", new float[] {1}));
        given(search.index(any(), anyString())).willReturn(chunks);

        service.add(Path.of("sample-bills/water.pdf"));

        verify(bills).save("water.pdf", WATER, chunks);
    }

    @Test
    void namesTheBillTheAnswerCameFrom() {
        theQuestionIsAbout(WATER, Detail.DUE_DATE);
        given(ai.writeAnswer(anyString(), anyString())).willReturn("It's due on 8 January 2027.");
        assertThat(service.answer("When is water due?"))
                .isEqualTo(Answer.fromTable("It's due on 8 January 2027.", true, new Bill(1, "bill.pdf", WATER)));
    }

    @Test
    void ignoresTheAiWordingWhenItChangesTheDate() {
        theQuestionIsAbout(WATER, Detail.DUE_DATE);
        given(ai.writeAnswer(anyString(), anyString())).willReturn("It's due on 9 January 2027.");
        assertThat(service.answer("When is water due?").text()).contains("8 January 2027").doesNotContain("9 January");
    }

    @Test
    void saysWhenTheBillDoesNotShowTheDetail() {
        theQuestionIsAbout(GYM, Detail.DUE_DATE);
        assertThat(service.answer("When is the gym due?").text())
                .isEqualTo("Your Ironwood Gym bill doesn't show a due date.");
        verify(ai, never()).writeAnswer(anyString(), anyString());
    }

    @Test
    void saysWhenNoBillFits() {
        given(bills.findAll()).willReturn(List.of(new Bill(1, "bill.pdf", WATER)));
        given(ai.route(anyString(), any())).willReturn(new QuestionRoute("subject", "", "", null, Detail.DUE_DATE));
        given(lookup.find(any(), any(), any())).willReturn(Optional.empty());
        assertThat(service.answer("When is my car loan due?")).isEqualTo(Answer.noBill(BillService.NO_BILL));
    }

    @Test
    void saysWhenThereAreNoBillsWithoutCallingTheAi() {
        given(bills.findAll()).willReturn(List.of());
        assertThat(service.answer("When is water due?")).isEqualTo(Answer.noBill(BillService.NO_BILL));
        verify(ai, never()).route(anyString(), any());
    }

    @Test
    void usesTheBillThatTheQuestionNames() {
        Bill named = new Bill(1, "december.pdf", WATER);
        given(bills.findAll()).willReturn(List.of(named, new Bill(2, "other.pdf", WATER)));
        given(ai.route(anyString(), any()))
                .willReturn(new QuestionRoute("water", "December", "Clearbrook Water", 1L, Detail.AMOUNT));
        assertThat(service.answer("How much was water in December?").fileName()).isEqualTo("december.pdf");
        verify(lookup, never()).find(any(), any(), any());
    }

    @Test
    void ignoresABillNumberThatBelongsToAnotherBiller() {
        theQuestionIsAbout(WATER, Detail.DUE_DATE);
        given(bills.findAll()).willReturn(List.of(new Bill(1, "bill.pdf", WATER), new Bill(2, "gym.pdf", GYM)));
        given(ai.route(anyString(), any()))
                .willReturn(new QuestionRoute("water", "January", "Clearbrook Water", 2L, Detail.DUE_DATE));
        assertThat(service.answer("When is water due?").fileName()).isEqualTo("bill.pdf");
    }

    @Test
    void ignoresABillNumberWhenTheQuestionNamesNoPeriod() {
        Bill next = new Bill(2, "december.pdf", WATER);
        given(bills.findAll()).willReturn(List.of(new Bill(1, "november.pdf", WATER), next));
        given(ai.route(anyString(), any()))
                .willReturn(new QuestionRoute("water", "", "Clearbrook Water", 1L, Detail.DUE_DATE));
        given(lookup.find(any(), any(), any())).willReturn(Optional.of(next));
        assertThat(service.answer("When is water due?").fileName()).isEqualTo("december.pdf");
    }

    @Test
    void answersAboutEveryBillWithoutTheAi() {
        given(bills.findAll()).willReturn(List.of(new Bill(1, "water.pdf", WATER)));
        assertThat(service.answer("What is due in January 2027?").text()).contains("$131.70 in total");
        verify(ai, never()).route(anyString(), any());
    }

    private void theSearchFinds(String passage, PassageAnswer raw) {
        List<Chunk> chunks = List.of(new Chunk(0, passage, new float[] {1}));
        given(bills.chunksOf(1)).willReturn(chunks);
        given(search.find(anyString(), any())).willReturn(List.of(passage));
        given(ai.answerFromPassages(anyString(), anyString(), any())).willReturn(raw);
    }

    @Test
    void answersTheSmallPrintFromTheTextWithItsQuote() {
        theQuestionIsAbout(WATER, Detail.OTHER);
        theSearchFinds("Interest of 1.5% a month applies.",
                new PassageAnswer("Interest of 1.5% a month", true, "It's 1.5% a month."));
        assertThat(service.answer("What's the interest on water?")).isEqualTo(new Answer("It's 1.5% a month.", true,
                List.of(new Bill(1, "bill.pdf", WATER)), "Interest of 1.5% a month", List.of("Interest of 1.5% a month applies.")));
    }

    @Test
    void doesNotGiveOneMonthsAmountForAnother() {
        theQuestionIsAbout(WATER, Detail.AMOUNT);
        given(ai.route(anyString(), any()))
                .willReturn(new QuestionRoute("water", "June", "Clearbrook Water", null, Detail.AMOUNT));
        theSearchFinds("Total $131.70", new PassageAnswer("", false, ""));
        assertThat(service.answer("How much was water in June?").found()).isFalse();
        verify(ai, never()).writeAnswer(anyString(), anyString());
    }

    @Test
    void saysItCouldNotFindAnAnswerWhoseQuoteIsMadeUp() {
        theQuestionIsAbout(WATER, Detail.OTHER);
        theSearchFinds("Interest of 1.5% a month applies.",
                new PassageAnswer("a late fee of $9", true, "The late fee is $9."));
        Answer answer = service.answer("What's the late fee on water?");
        assertThat(answer.found()).isFalse();
        assertThat(answer.text()).isEqualTo("I couldn't find that on your Clearbrook Water bill.");
    }

    private void theQuestionNamesNoBill(PassageAnswer raw) {
        Bill gym = new Bill(1, "gym.pdf", GYM);
        given(bills.findAll()).willReturn(List.of(gym));
        given(ai.route(anyString(), any())).willReturn(new QuestionRoute("freezing", "", "", null, Detail.OTHER));
        given(lookup.find(any(), any(), any())).willReturn(Optional.empty(), Optional.of(gym));
        given(search.closestBill(anyString(), any())).willReturn(Optional.of(gym));
        theSearchFinds("You can freeze for 60 days.", raw);
    }

    @Test
    void searchesEveryBillWhenTheQuestionNamesNone() {
        theQuestionNamesNoBill(new PassageAnswer("freeze for 60 days", true, "Up to 60 days."));
        Answer answer = service.answer("How long can I freeze for?");
        assertThat(answer.text()).isEqualTo("Up to 60 days.");
        assertThat(answer.fileName()).isEqualTo("gym.pdf");
    }

    @Test
    void doesNotNameABillThatWasOnlyAGuess() {
        theQuestionNamesNoBill(new PassageAnswer("", false, ""));
        assertThat(service.answer("How do I renew my magazine?")).isEqualTo(Answer.noBill(BillService.NO_BILL));
    }

    @Test
    void explainsWhyABillFromSprint1CannotBeSearched() {
        theQuestionIsAbout(WATER, Detail.OTHER);
        given(bills.chunksOf(1)).willReturn(List.of());
        assertThat(service.answer("What's the late fee on water?").text()).isEqualTo(BillService.NO_TEXT);
        verify(ai, never()).answerFromPassages(anyString(), anyString(), any());
    }
}
