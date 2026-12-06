package com.medibee.webapp.patient;

import com.medibee.webapp.appointments.BookingGatewayClient;
import com.medibee.webapp.appointments.BookingGatewayClient.AppointmentView;
import com.medibee.webapp.auth.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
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
    private final BookingGatewayClient bookingClient;

    public PatientPortalController(@Value("${medibee.gateway-url}") String gatewayUrl, BookingGatewayClient bookingClient) {
        this.bookingClient = bookingClient;
        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
    }

    @GetMapping("/dashboard")
    public String dashboard(
            @AuthenticationPrincipal AuthenticatedUser user,
            HttpSession session,
            @RequestParam(required = false) String saved,
            Model model) {
        SessionIdentity identity = resolvePatientSession(user, session);
        model.addAttribute("previewMode", identity.previewMode());
        model.addAttribute("patientUserId", identity.userId());
        model.addAttribute("saved", "true".equalsIgnoreCase(saved));

        try {
            Map<?, ?> history = client.get()
                    .uri("/api/v1/medical/patients/me/history")
                    .header("X-User-Id", identity.userId())
                    .header("X-User-Role", identity.role())
                    .headers(headers -> {
                        if (identity.token() != null) headers.setBearerAuth(identity.token());
                    })
                    .retrieve()
                    .body(Map.class);
            Object profile = history != null ? history.get("profile") : null;
            model.addAttribute("profile", profile);
            model.addAttribute("profileComplete", isProfileComplete(profile));
            model.addAttribute("visits", history != null && history.get("visits") instanceof List<?> v ? v : List.of());
            model.addAttribute("prescriptions",
                    history != null && history.get("prescriptions") instanceof List<?> p ? p : List.of());
            model.addAttribute("serviceUnavailable", false);
        } catch (Exception ex) {
            model.addAttribute("profile", null);
            model.addAttribute("profileComplete", false);
            model.addAttribute("visits", List.of());
            model.addAttribute("prescriptions", List.of());
            model.addAttribute("serviceUnavailable", true);
        }

        var bookings = bookingClient.fetchMyAppointments(UUID.fromString(identity.userId()), identity.token());
        Map<String, AppointmentView> appointments = new java.util.HashMap<>();
        bookings.appointments().forEach(booking -> appointments.put(booking.appointmentId().toString(), booking));
        model.addAttribute("appointmentsById", appointments);
        model.addAttribute("appointmentError", bookings.errorMessage());
        model.addAttribute("declinedBookings", bookings.appointments().stream()
                .filter(booking -> "REJECTED".equals(booking.status()))
                .toList());
        model.addAttribute("upcoming", bookings.appointments().stream()
                .filter(booking -> List.of("BOOKED", "ACCEPTED", "CHECKED_IN", "IN_QUEUE").contains(booking.status()))
                .sorted(java.util.Comparator.comparing(AppointmentView::date).thenComparing(AppointmentView::startTime, java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .toList());
        return "patient/dashboard";
    }

    @GetMapping("/profile")
    public String profileForm(@AuthenticationPrincipal AuthenticatedUser user, HttpSession session, Model model) {
        SessionIdentity identity = resolvePatientSession(user, session);
        model.addAttribute("previewMode", identity.previewMode());
        model.addAttribute("patientUserId", identity.userId());

        if (!model.containsAttribute("profileForm")) {
            PatientProfileForm form = new PatientProfileForm();
            try {
                Map<?, ?> existing = client.get()
                        .uri("/api/v1/medical/patients/me")
                        .header("X-User-Id", identity.userId())
                        .header("X-User-Role", identity.role())
                    .headers(headers -> {
                        if (identity.token() != null) headers.setBearerAuth(identity.token());
                    })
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
            @AuthenticationPrincipal AuthenticatedUser user,
            HttpSession session,
            @ModelAttribute("profileForm") PatientProfileForm form,
            Model model,
            RedirectAttributes redirectAttributes) {
        SessionIdentity identity = resolvePatientSession(user, session);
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
                    .headers(headers -> {
                        if (identity.token() != null) headers.setBearerAuth(identity.token());
                    })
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

    private SessionIdentity resolvePatientSession(AuthenticatedUser user, HttpSession session) {
        if (user != null) {
            return new SessionIdentity(user.id().toString(), "PATIENT", false, user.accessToken());
        }
        Object userIdObj = session.getAttribute(SESSION_USER_ID);
        Object roleObj = session.getAttribute(SESSION_USER_ROLE);
        if (userIdObj != null && roleObj != null) {
            return new SessionIdentity(userIdObj.toString(), roleObj.toString(), false, null);
        }
        // Preview session fallback until Member 1's login-rbac populates session attributes
        return new SessionIdentity(UUID.fromString(DEMO_PATIENT_ID).toString(), "PATIENT", true, null);
    }

    private record SessionIdentity(String userId, String role, boolean previewMode, String token) {
    }
}
