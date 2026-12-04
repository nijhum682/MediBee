package com.medibee.webapp.patient;

import com.medibee.webapp.appointments.PatientSessionHelper;
import com.medibee.webapp.patient.PatientClinicalFacade.DashboardSnapshot;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Patient dashboard and profile pages backed by patient-medical-service via API Gateway.
 */
@Controller
@RequestMapping("/patient")
public class PatientPortalController {

    private static final String SESSION_USER_ID = "MEDIBEE_USER_ID";
    private static final String SESSION_USER_ROLE = "MEDIBEE_USER_ROLE";
    private static final String DEMO_PATIENT_ID = "11111111-1111-1111-1111-111111111111";

    private final RestClient client;
    private final PatientSessionHelper patientSessionHelper;
    private final PatientClinicalFacade clinicalFacade;

    public PatientPortalController(
            @Value("${medibee.gateway-url}") String gatewayUrl,
            PatientSessionHelper patientSessionHelper,
            PatientClinicalFacade clinicalFacade) {
        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
        this.patientSessionHelper = patientSessionHelper;
        this.clinicalFacade = clinicalFacade;
    }

    @GetMapping("/dashboard")
    public String dashboard(
            Authentication authentication,
            HttpSession session,
            @RequestParam(required = false) String saved,
            Model model) {
        SessionIdentity identity = resolvePatientSession(authentication, session);
        model.addAttribute("previewMode", identity.previewMode());
        model.addAttribute("patientUserId", identity.userId());
        model.addAttribute("saved", "true".equalsIgnoreCase(saved));

        DashboardSnapshot snapshot = clinicalFacade.loadDashboard(UUID.fromString(identity.userId()));
        model.addAttribute("profile", snapshot.profile());
        model.addAttribute("profileComplete", isProfileComplete(snapshot.profile()));
        model.addAttribute("upcomingVisits", snapshot.upcomingVisits());
        model.addAttribute("previousVisits", snapshot.previousVisits());
        model.addAttribute("prescriptions", snapshot.prescriptions());
        model.addAttribute("serviceUnavailable", snapshot.serviceUnavailable());

        return "patient/dashboard";
    }

    @GetMapping("/profile")
    public String profileForm(Authentication authentication, HttpSession session, Model model) {
        SessionIdentity identity = resolvePatientSession(authentication, session);
        model.addAttribute("previewMode", identity.previewMode());
        model.addAttribute("patientUserId", identity.userId());

        if (!model.containsAttribute("profileForm")) {
            PatientProfileForm form = new PatientProfileForm();
            try {
                Map<?, ?> existing = client.get()
                        .uri("/api/v1/medical/patients/me")
                        .header("X-User-Id", identity.userId())
                        .header("X-User-Role", identity.role())
                        .retrieve()
                        .body(Map.class);
                if (existing != null) {
                    populateForm(form, existing);
                }
            } catch (RestClientResponseException ex) {
                if (ex.getStatusCode().value() != 404) {
                    model.addAttribute("loadError", "Could not load existing profile from medical service.");
                }
            } catch (Exception ex) {
                model.addAttribute("loadError", "Medical service is currently unavailable.");
            }
            model.addAttribute("profileForm", form);
        }

        return "patient/profile";
    }

    @PostMapping("/profile")
    public String saveProfile(
            Authentication authentication,
            HttpSession session,
            @ModelAttribute("profileForm") PatientProfileForm form,
            Model model,
            RedirectAttributes redirectAttributes) {
        SessionIdentity identity = resolvePatientSession(authentication, session);
        model.addAttribute("previewMode", identity.previewMode());
        model.addAttribute("patientUserId", identity.userId());

        if (form.getFullName() == null || form.getFullName().isBlank()) {
            model.addAttribute("errorMessage", "Full name is required.");
            return "patient/profile";
        }

        try {
            client.put()
                    .uri("/api/v1/medical/patients/me")
                    .header("X-User-Id", identity.userId())
                    .header("X-User-Role", identity.role())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
            redirectAttributes.addAttribute("saved", "true");
            return "redirect:/patient/dashboard";
        } catch (RestClientResponseException ex) {
            model.addAttribute("errorMessage", "Could not save profile (" + ex.getStatusCode().value() + "). Please check your input.");
            return "patient/profile";
        } catch (Exception ex) {
            model.addAttribute("errorMessage", "Medical service is unavailable. Please try again later.");
            return "patient/profile";
        }
    }

    private void populateForm(PatientProfileForm form, Map<?, ?> data) {
        form.setFullName(asString(data.get("fullName")));
        String dob = asString(data.get("dateOfBirth"));
        if (dob != null && !dob.isBlank()) {
            form.setDateOfBirth(LocalDate.parse(dob));
        }
        form.setGender(asString(data.get("gender")));
        form.setBloodGroup(asString(data.get("bloodGroup")));
        form.setPhone(asString(data.get("phone")));
        form.setAddress(asString(data.get("address")));
        form.setEmergencyContactName(asString(data.get("emergencyContactName")));
        form.setEmergencyContactPhone(asString(data.get("emergencyContactPhone")));
        form.setAllergies(asString(data.get("allergies")));
        form.setChronicConditions(asString(data.get("chronicConditions")));
    }

    private boolean isProfileComplete(Object profileObj) {
        if (!(profileObj instanceof Map<?, ?> profile)) {
            return false;
        }
        return hasText(profile.get("fullName"))
                && hasText(profile.get("dateOfBirth"))
                && hasText(profile.get("gender"))
                && hasText(profile.get("bloodGroup"))
                && hasText(profile.get("phone"))
                && hasText(profile.get("emergencyContactName"));
    }

    private boolean hasText(Object value) {
        return value != null && !value.toString().isBlank();
    }

    private String asString(Object value) {
        return value == null ? null : value.toString();
    }

    private SessionIdentity resolvePatientSession(Authentication authentication, HttpSession session) {
        return patientSessionHelper.resolvePatientId(authentication, session)
                .map(id -> new SessionIdentity(id.toString(), "PATIENT", false))
                .orElseGet(() -> resolvePatientSession(session));
    }

    private SessionIdentity resolvePatientSession(HttpSession session) {
        Object userIdObj = session.getAttribute(SESSION_USER_ID);
        Object roleObj = session.getAttribute(SESSION_USER_ROLE);
        if (userIdObj != null && roleObj != null) {
            return new SessionIdentity(userIdObj.toString(), roleObj.toString(), false);
        }
        // Preview session fallback until Member 1's login-rbac populates session attributes
        return new SessionIdentity(UUID.fromString(DEMO_PATIENT_ID).toString(), "PATIENT", true);
    }

    private record SessionIdentity(String userId, String role, boolean previewMode) {
    }
}
