package com.medibee.patientmedicalservice.assistant;

import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Adapter pattern: adapts an external AI provider HTTP endpoint to the HospitalAssistant interface,
 * falling back transparently to FaqHospitalAssistant if disabled, unconfigured, or unavailable.
 */
@Component
@Primary
public class ExternalAiProviderAdapter implements HospitalAssistant {

    private final HospitalAssistant fallback;
    private final RestClient restClient;
    private final boolean externalEnabled;
    private final String providerUrl;
    private final String apiKey;

    public ExternalAiProviderAdapter(
            @Qualifier("faqHospitalAssistant") HospitalAssistant fallback,
            @Value("${medibee.assistant.external-enabled:false}") boolean externalEnabled,
            @Value("${medibee.assistant.provider-url:}") String providerUrl,
            @Value("${medibee.assistant.api-key:}") String apiKey) {
        this.fallback = fallback;
        this.externalEnabled = externalEnabled;
        this.providerUrl = providerUrl == null ? "" : providerUrl.trim();
        this.apiKey = apiKey == null ? "" : apiKey.trim();

        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(4));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public AssistantReply answer(String question) {
        if (!externalEnabled || providerUrl.isEmpty()) {
            return fallback.answer(question);
        }
        try {
            var requestSpec = restClient.post()
                    .uri(providerUrl)
                    .contentType(MediaType.APPLICATION_JSON);
            if (!apiKey.isEmpty()) {
                requestSpec = requestSpec.header("Authorization", "Bearer " + apiKey);
            }
            Map<?, ?> response = requestSpec
                    .body(Map.of(
                            "question", question,
                            "systemScope", "MediBee Hospital FAQ and appointment guidance only. No diagnosis or prescription."))
                    .retrieve()
                    .body(Map.class);
            if (response != null && response.get("answer") != null && !response.get("answer").toString().isBlank()) {
                return new AssistantReply(response.get("answer").toString().trim(), "EXTERNAL_PROVIDER", false);
            }
        } catch (Exception ignored) {
            // Fall back to reliable FAQ guidance when external AI provider is unreachable.
        }
        return fallback.answer(question);
    }
}
