package com.medibee.patientmedicalservice.assistant;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public hospital FAQ and appointment guidance endpoints.
 */
@RestController
@RequestMapping("/api/v1/medical/assistant")
public class AssistantController {

    private final HospitalAssistantService service;

    public AssistantController(HospitalAssistantService service) {
        this.service = service;
    }

    @PostMapping("/ask")
    public AssistantResponse ask(@Valid @RequestBody AskAssistantRequest request) {
        return service.ask(request.question());
    }

    @GetMapping("/prompts")
    public AssistantPromptsResponse prompts() {
        return service.getPrompts();
    }
}
