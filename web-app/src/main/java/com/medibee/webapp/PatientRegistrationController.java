package com.medibee.webapp;

import jakarta.validation.Valid;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/register/patient")
public class PatientRegistrationController {

    private final RestClient client;

    public PatientRegistrationController(@Value("${medibee.gateway-url}") String gatewayUrl) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
    }

    @GetMapping
    public String showForm(Model model) {
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new PatientRegistrationForm());
        }
        return "auth/register-patient";
    }

    @PostMapping
    public String submit(
            @Valid @ModelAttribute("form") PatientRegistrationForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (form.getPassword() != null
                && !form.getPassword().isBlank()
                && !form.getPassword().equals(form.getConfirmPassword())) {
            bindingResult.rejectValue("confirmPassword", "password.mismatch", "Passwords do not match.");
        }

        if (bindingResult.hasErrors()) {
            form.clearPasswords();
            return "auth/register-patient";
        }

        try {
            var payload = Map.of(
                    "fullName", form.getFullName().trim(),
                    "email", form.getEmail().trim(),
                    "phone", form.getPhone().trim(),
                    "password", form.getPassword());

            @SuppressWarnings("unchecked")
            Map<String, Object> created = client.post()
                    .uri("/api/v1/identity/patients/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            redirectAttributes.addFlashAttribute("registeredAccount", created);
            return "redirect:/register/patient?registered";
        } catch (HttpClientErrorException.Conflict ex) {
            form.clearPasswords();
            bindingResult.rejectValue("email", "email.duplicate", "An account with this email already exists.");
            return "auth/register-patient";
        } catch (HttpClientErrorException.BadRequest ex) {
            form.clearPasswords();
            model.addAttribute("errorMessage", "Please check your registration details and try again.");
            return "auth/register-patient";
        } catch (RestClientException ex) {
            form.clearPasswords();
            model.addAttribute("errorMessage", "Registration service is currently unavailable. Please try again later.");
            return "auth/register-patient";
        }
    }
}
