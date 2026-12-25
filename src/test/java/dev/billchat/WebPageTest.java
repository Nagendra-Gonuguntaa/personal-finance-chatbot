package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Sends the requests that the web page sends, through the whole app. Only Gemini and the date are stand-ins. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:web")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(StandInApplication.StandIns.class)
class WebPageTest {

    @TestConfiguration
    static class ChristmasDay {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired MockMvc web;
    @Autowired BillRepository bills;

    @BeforeEach
    void startWithNoBills() {
        bills.findAll().forEach(bill -> bills.delete(bill.id()));
    }

    private ResultActions add(String name, byte[] content) throws Exception {
        return web.perform(multipart("/api/bills").file(new MockMultipartFile("file", name, null, content)));
    }

    private void addSample(String file) throws Exception {
        add(file, Files.readAllBytes(Path.of("sample-bills", file))).andExpect(status().isCreated());
    }

    private ResultActions ask(String question) throws Exception {
        return web.perform(post("/api/questions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\": \"" + question + "\"}"));
    }

    @Test
    void servesThePage() throws Exception {
        web.perform(get("/index.html")).andExpect(status().isOk());
    }

    @Test
    void addsAPdfAndShowsItsFourDetails() throws Exception {
        addSample("gym-no-due-date.pdf");
        web.perform(get("/api/bills")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fileName").value("gym-no-due-date.pdf"))
                .andExpect(jsonPath("$[0].biller").value("Ironwood Gym"))
                .andExpect(jsonPath("$[0].amount").value("$39.00"))
                .andExpect(jsonPath("$[0].billDate").value("18 December 2026"))
                .andExpect(jsonPath("$[0].dueDate").value(nullValue()));
    }

    @Test
    void addsAPhotoAndAnswersFromItsSmallPrint() throws Exception {
        addSample("photos/dentist.jpg");
        ask("What does the dentist charge for a missed visit?")
                .andExpect(jsonPath("$.quote").value("A missed visit is charged at $45.00."))
                .andExpect(jsonPath("$.bills[0].fileName").value("dentist.jpg"));
    }

    @Test
    void explainsWhyAFileCannotBeUsed() throws Exception {
        add("notes.pdf", "just some text".getBytes()).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("I can only read bills that are PDF or JPEG files."));
        add("unreadable.jpg", Files.readAllBytes(Path.of("sample-bills/photos/unreadable.jpg")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(JpegTextReader.UNREADABLE));
        assertThat(bills.findAll()).isEmpty();
    }

    @Test
    void answersAboutOneBill() throws Exception {
        addSample("water.pdf");
        ask("When is my water bill due?").andExpect(status().isOk())
                .andExpect(jsonPath("$.found").value(true))
                .andExpect(jsonPath("$.text").value(containsString("8 January 2027")));
    }

    @Test
    void answersAboutAllBills() throws Exception {
        addSample("internet.pdf");
        addSample("mobile-phone.pdf");
        addSample("water.pdf");
        ask("How much do I owe this month?")
                .andExpect(jsonPath("$.text").value(containsString("$101.99 in total")))
                .andExpect(jsonPath("$.bills[0].fileName").value("mobile-phone.pdf"))
                .andExpect(jsonPath("$.bills[1].fileName").value("internet.pdf"))
                .andExpect(jsonPath("$.bills", hasSize(2)));
    }

    @Test
    void forgetsADeletedBill() throws Exception {
        addSample("water.pdf");
        long id = bills.findAll().getFirst().id();
        assertThat(bills.chunksOf(id)).isNotEmpty();

        web.perform(delete("/api/bills/" + id)).andExpect(status().isNoContent());

        assertThat(bills.chunksOf(id)).isEmpty();
        ask("When is my water bill due?").andExpect(jsonPath("$.text").value(BillService.NO_BILL));
        web.perform(delete("/api/bills/" + id)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value(containsString("don't have that bill")));
    }

    @Test
    void refusesAnEmptyQuestion() throws Exception {
        ask("  ").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("Please ask a question")));
    }
}
