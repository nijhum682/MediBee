package com.medibee.webapp;

import com.medibee.webapp.common.GatewayRestClientFactory;
import jakarta.validation.Valid;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;

@Controller
public class StaffRegistrationController {

    private final RestClient client;

    public StaffRegistrationController(GatewayRestClientFactory clientFactory) {
        this.client = clientFactory.createClient(Duration.ofSeconds(3), Duration.ofSeconds(5));
    }

    @GetMapping("/register/admin")
    public String showAdminForm() {
        return "auth/register-admin";
    }

    @PostMapping("/register/admin")
    public String submitAdminForm(@RequestParam String fullName, @RequestParam String email,
            @RequestParam String phone, @RequestParam String password, @RequestParam String code, Model model) {
        try {
            client.post().uri("/api/v1/identity/auth/register-admin")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("fullName", fullName, "email", email, "phone", phone, "password", password, "code", code))
                    .retrieve().toBodilessEntity();
            return "redirect:/register/admin?created";
        } catch (RestClientResponseException ex) {
            String message = switch (ex.getStatusCode().value()) {
                case 403 -> "Check your admin signup code with your system administrator.";
                case 409 -> "An account already uses this email address.";
                case 400 -> "Check your account details and try again.";
                default -> "Registration is currently unavailable. Please try again shortly.";
            };
            model.addAttribute("errorMessage", message);
        } catch (org.springframework.web.client.ResourceAccessException ex) {
            model.addAttribute("errorMessage", "Registration is currently unavailable. Please try again shortly.");
        }
        model.addAttribute("fullName", fullName);
        model.addAttribute("email", email);
        model.addAttribute("phone", phone);
        return "auth/register-admin";
    }

    @GetMapping("/register/doctor")
    public String showDoctorForm(Model model) {
        model.addAttribute("doctorForm", new DoctorRegistrationForm());
        return "auth/register-doctor";
    }

    @PostMapping("/register/doctor")
    public String submitDoctorForm(
            @Valid @ModelAttribute("doctorForm") DoctorRegistrationForm form,
            BindingResult bindingResult,
            Model model) {
        validatePasswordAndDocuments(form.getPassword(), form.getConfirmPassword(), form.getDocuments(), bindingResult);
        if (bindingResult.hasErrors()) {
            return "auth/register-doctor";
        }

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("fullName", form.getFullName());
        body.add("email", form.getEmail());
        body.add("phone", form.getPhone());
        body.add("password", form.getPassword());
        body.add("bmdcNumber", form.getBmdcNumber());
        if (form.getSpecialization() != null && !form.getSpecialization().isBlank()) {
            body.add("specialization", form.getSpecialization());
        }
        appendDocuments(body, form.getDocuments());

        return submitStaffRegistration("/api/v1/identity/staff/doctors/register", body, "auth/register-doctor",
                "Doctor application submitted! Your account is currently PENDING administrator approval. Staff features remain locked until approved.",
                model, () -> model.addAttribute("doctorForm", new DoctorRegistrationForm()));
    }

    @GetMapping("/register/assistant")
    public String showAssistantForm(Model model) {
        model.addAttribute("assistantForm", new AssistantRegistrationForm());
        return "auth/register-assistant";
    }

    @PostMapping("/register/assistant")
    public String submitAssistantForm(
            @Valid @ModelAttribute("assistantForm") AssistantRegistrationForm form,
            BindingResult bindingResult,
            Model model) {
        validatePasswordAndDocuments(form.getPassword(), form.getConfirmPassword(), form.getDocuments(), bindingResult);
        if (bindingResult.hasErrors()) {
            return "auth/register-assistant";
        }

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("fullName", form.getFullName());
        body.add("email", form.getEmail());
        body.add("phone", form.getPhone());
        body.add("password", form.getPassword());
        if (form.getDepartment() != null && !form.getDepartment().isBlank()) {
            body.add("department", form.getDepartment());
        }
        appendDocuments(body, form.getDocuments());

        return submitStaffRegistration("/api/v1/identity/staff/assistants/register", body, "auth/register-assistant",
                "Medical assistant application submitted! Your account is currently PENDING administrator approval. Staff features remain locked until approved.",
                model, () -> model.addAttribute("assistantForm", new AssistantRegistrationForm()));
    }

    private void validatePasswordAndDocuments(
            String password,
            String confirmPassword,
            List<MultipartFile> documents,
            BindingResult bindingResult) {
        if (password != null && !password.equals(confirmPassword)) {
            bindingResult.rejectValue("confirmPassword", "password.mismatch", "Passwords do not match");
        }
        boolean hasFile = documents != null && documents.stream().anyMatch(f -> f != null && !f.isEmpty());
        if (!hasFile) {
            bindingResult.rejectValue("documents", "documents.required", "At least one verification document (PDF, PNG, or JPEG) is required");
        }
    }

    private void appendDocuments(MultiValueMap<String, Object> body, List<MultipartFile> documents) {
        for (MultipartFile file : documents) {
            if (file == null || file.isEmpty()) {
                continue;
            }
            try {
                byte[] bytes = file.getBytes();
                String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document.pdf";
                HttpHeaders headers = new HttpHeaders();
                headers.setContentDisposition(ContentDisposition.formData().name("documents").filename(filename).build());
                if (file.getContentType() != null) {
                    headers.setContentType(MediaType.parseMediaType(file.getContentType()));
                }
                ByteArrayResource resource = new ByteArrayResource(bytes) {
                    @Override
                    public String getFilename() {
                        return filename;
                    }
                };
                body.add("documents", new HttpEntity<>(resource, headers));
            } catch (IOException ex) {
                throw new IllegalStateException("Could not read uploaded document.", ex);
            }
        }
    }

    private String submitStaffRegistration(
            String uri,
            MultiValueMap<String, Object> body,
            String viewName,
            String successMessage,
            Model model,
            Runnable resetForm) {
        try {
            Map<?, ?> response = client.post()
                    .uri(uri)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            model.addAttribute("successMessage", successMessage);
            if (response != null) {
                model.addAttribute("registeredAccount", response);
                model.addAttribute("accountStatus", response.get("status"));
                model.addAttribute("registeredEmail", response.get("email"));
            }
            resetForm.run();
        } catch (RestClientResponseException ex) {
            String errorMessage = extractErrorMessage(ex);
            model.addAttribute("errorMessage", errorMessage);
        } catch (Exception ex) {
            model.addAttribute("errorMessage", "Registration service is currently unavailable. Please try again shortly.");
        }
        return viewName;
    }

    private String extractErrorMessage(RestClientResponseException ex) {
        try {
            Map<?, ?> errorBody = ex.getResponseBodyAs(Map.class);
            if (errorBody != null && errorBody.get("message") != null) {
                return errorBody.get("message").toString();
            }
        } catch (Exception ignored) {
        }
        return "Registration could not be completed. Please review your details.";
    }
}
