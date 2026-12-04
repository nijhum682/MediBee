package com.medibee.webapp.assistant;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AssistantChatControllerTests {

    private static final Pattern CSRF_INPUT =
            Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"");

    @Autowired
    private MockMvc mvc;

    @Test
    void rendersAssistantChatWithDisclaimerAndSuggestedPrompts() throws Exception {
        mvc.perform(get("/assistant"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("MediBee Assistant")))
                .andExpect(content().string(containsString("General hospital information only")))
                .andExpect(content().string(containsString("How do I book an appointment?")));
    }

    @Test
    void rejectsBlankQuestionOnSubmit() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MvcResult page = mvc.perform(get("/assistant").session(session))
                .andExpect(status().isOk())
                .andReturn();
        Matcher matcher = CSRF_INPUT.matcher(page.getResponse().getContentAsString());
        String csrfToken = matcher.find() ? matcher.group(1) : "";

        mvc.perform(post("/assistant")
                        .session(session)
                        .param("_csrf", csrfToken)
                        .param("question", "   "))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Please enter a question.")));
    }

    @Test
    void rendersFloatingWidgetOnHomeAndHandlesJsonAsk() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MvcResult home = mvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ask MediBee")))
                .andExpect(content().string(containsString("medibee-chat-panel")))
                .andReturn();

        Matcher matcher = Pattern.compile("id=\"medibee-chat-csrf\"[^>]*value=\"([^\"]+)\"")
                .matcher(home.getResponse().getContentAsString());
        String csrfToken = matcher.find() ? matcher.group(1) : "";

        mvc.perform(post("/assistant/api/ask")
                        .session(session)
                        .header("X-CSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\": \"What are the hospital hours?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer", containsString("24/7")));
    }
}
