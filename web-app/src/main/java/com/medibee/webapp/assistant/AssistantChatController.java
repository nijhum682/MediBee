package com.medibee.webapp.assistant;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.client.RestClient;

/**
 * Hospital FAQ and appointment guidance chat page backed by patient-medical-service via API Gateway.
 */
@Controller
@RequestMapping("/assistant")
public class AssistantChatController {

    private static final String DEFAULT_DISCLAIMER =
            "General hospital information only. MediBee Assistant cannot provide medical diagnoses, "
                    + "prescriptions, or access personal medical records.";

    private static final List<String> FALLBACK_PROMPTS = List.of(
            "How do I book an appointment?",
            "What are the hospital hours and location?",
            "How can I find an approved doctor?",
            "How does check-in and serial queue work?");

    private final RestClient client;

    public AssistantChatController(@Value("${medibee.gateway-url}") String gatewayUrl) {
        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(4));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
    }

    @GetMapping
    public String chatPage(Model model) {
        loadPrompts(model);
        return "assistant/chat";
    }

    @PostMapping
    public String askQuestion(@RequestParam(required = false) String question, Model model) {
        loadPrompts(model);
        if (question == null || question.isBlank()) {
            model.addAttribute("errorMessage", "Please enter a question.");
            return "assistant/chat";
        }

        String trimmed = question.trim();
        model.addAttribute("question", trimmed);
        try {
            Map<?, ?> response = client.post()
                    .uri("/api/v1/medical/assistant/ask")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("question", trimmed))
                    .retrieve()
                    .body(Map.class);
            if (response != null) {
                model.addAttribute("answer", response.get("answer"));
                model.addAttribute("source", response.get("source"));
                model.addAttribute("blockedClinical", Boolean.TRUE.equals(response.get("blockedClinicalRequest")));
                if (response.get("disclaimer") != null) {
                    model.addAttribute("disclaimer", response.get("disclaimer").toString());
                }
            }
        } catch (Exception ex) {
            model.addAttribute("errorMessage", "Assistant service is currently unavailable. Please try again shortly.");
        }
        return "assistant/chat";
    }

    @PostMapping("/api/ask")
    @ResponseBody
    public Map<String, Object> askJson(@RequestBody(required = false) Map<String, String> body) {
        String question = body == null ? "" : body.getOrDefault("question", "").trim();
        if (question.isEmpty()) {
            return Map.of(
                    "answer", "Please enter a question.",
                    "disclaimer", DEFAULT_DISCLAIMER,
                    "blockedClinicalRequest", false);
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = client.post()
                    .uri("/api/v1/medical/assistant/ask")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("question", question))
                    .retrieve()
                    .body(Map.class);
            if (response != null) {
                return response;
            }
        } catch (Exception ignored) {
            // Return graceful offline message for floating widget
        }
        return Map.of(
                "answer", "MediBee Hospital (Fulbarigate, Khulna) is open 24/7. Live assistant is temporarily offline; please check Doctors (/doctors) or call +880 1641-930120.",
                "disclaimer", DEFAULT_DISCLAIMER,
                "blockedClinicalRequest", false);
    }

    private void loadPrompts(Model model) {
        try {
            Map<?, ?> prompts = client.get()
                    .uri("/api/v1/medical/assistant/prompts")
                    .retrieve()
                    .body(Map.class);
            if (prompts != null) {
                model.addAttribute("disclaimer",
                        prompts.get("disclaimer") != null ? prompts.get("disclaimer").toString() : DEFAULT_DISCLAIMER);
                model.addAttribute("suggestedPrompts",
                        prompts.get("suggestedPrompts") instanceof List<?> list ? list : FALLBACK_PROMPTS);
                return;
            }
        } catch (Exception ignored) {
            // Fall back to static prompts when medical service is offline.
        }
        model.addAttribute("disclaimer", DEFAULT_DISCLAIMER);
        model.addAttribute("suggestedPrompts", FALLBACK_PROMPTS);
    }
}
