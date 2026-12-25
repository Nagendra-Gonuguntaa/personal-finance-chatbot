package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class ChatWindowTest {

    private final BillService service = mock(BillService.class);

    private String chat(String typed) throws IOException {
        ByteArrayOutputStream shown = new ByteArrayOutputStream();
        new ChatWindow(service, new BufferedReader(new StringReader(typed)), new PrintStream(shown)).run();
        return shown.toString();
    }

    @Test
    void confirmsTheFileAndShowsAllFourDetails() throws IOException {
        given(service.add(Path.of("my bills/gym.pdf"))).willReturn(new Bill(1, "gym.pdf",
                new BillDetails("Ironwood Gym", new BigDecimal("1039.00"), LocalDate.of(2026, 12, 18), null)));
        assertThat(chat("add \"my bills/gym.pdf\"\nquit\n")).contains("Added gym.pdf", "Ironwood Gym", "$1,039.00",
                "18 December 2026").containsPattern("due date +not found");
    }

    @Test
    void showsWhyAFileWasRefusedAndCarriesOn() throws IOException {
        given(service.add(any())).willThrow(new BillFileException("That isn't a PDF."));
        assertThat(chat("add photo.png\nquit\n")).contains("That isn't a PDF.", "Bye!");
    }

    @Test
    void treatsAnythingElseAsAQuestion() throws IOException {
        given(service.answer("add up my bills")).willReturn(Answer.noBill("an answer"));
        assertThat(chat("add up my bills\n")).contains("an answer");
        verify(service, never()).add(any());
    }

    @Test
    void survivesAnAiFailureWithoutRepeatingItsMessage() throws IOException {
        given(service.answer(anyString())).willThrow(new IllegalStateException("private bill text"));
        assertThat(chat("when is water due?\n")).contains("didn't answer properly").doesNotContain("private bill text");
    }

    @Test
    void showsTheBillAndTheWordsAnAnswerCameFrom() throws IOException {
        given(service.answer(anyString())).willReturn(new Answer("It's $8.50.", true,
                List.of(new Bill(1, "phone.pdf", new BillDetails("Pebble Mobile", null, null, null))),
                "a late fee of\n$8.50", List.of()));
        assertThat(chat("late fee?\n")).contains("It's $8.50.\n(From phone.pdf: \"a late fee of $8.50\")");
    }
}
