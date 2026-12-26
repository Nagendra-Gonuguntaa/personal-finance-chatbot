package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/** Starts only the web layer, with a stand-in for BillService that fails on demand. */
@WebMvcTest(BillController.class)
@ActiveProfiles("test")
class ErrorMessagesTest {

    @Autowired MockMvc web;
    @MockitoBean BillService service;

    @Test
    void hidesTheTextOfAnUnexpectedFailure() throws Exception {
        given(service.answer(anyString())).willThrow(new IllegalStateException("private bill text"));
        MockHttpServletResponse response = web.perform(post("/api/questions")
                .contentType(MediaType.APPLICATION_JSON).content("{\"question\": \"When is water due?\"}"))
                .andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(502);
        assertThat(response.getContentAsString()).contains("AI service").doesNotContain("private bill text");
    }

    @Test
    void explainsAFileThatIsTooBig() throws Exception {
        given(service.add(anyString(), any())).willThrow(new MaxUploadSizeExceededException(1));
        MockHttpServletResponse response = web.perform(multipart("/api/bills")
                .file(new MockMultipartFile("file", "big.pdf", null, new byte[] {1}))).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(413);
        assertThat(response.getContentAsString()).contains(BillTextReader.TOO_BIG);
    }

    @Test
    void asksForAFileWhenNoneWasSent() throws Exception {
        MockHttpServletResponse response = web.perform(post("/api/bills")).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).contains("Please choose a file");
    }

    @Test
    void dropsFoldersFromTheFileName() throws Exception {
        given(service.add(anyString(), any())).willThrow(new BillFileException("stop here"));
        web.perform(multipart("/api/bills")
                .file(new MockMultipartFile("file", "C:\\private\\water.pdf", null, new byte[] {1})));
        verify(service).add("water.pdf", new byte[] {1});
    }
}
