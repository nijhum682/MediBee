package com.medibee.webapp.patient;

import com.medibee.webapp.appointments.BookingGatewayClient;
import com.medibee.webapp.appointments.BookingGatewayClient.AppointmentView;
import com.medibee.webapp.appointments.BookingGatewayClient.AppointmentsResult;
import com.medibee.webapp.appointments.LiveQueueGatewayClient;
import com.medibee.webapp.appointments.LiveQueueGatewayClient.LiveQueueResult;
import com.medibee.webapp.appointments.LiveQueueGatewayClient.LiveQueueStatusView;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Facade pattern: aggregates patient medical history (Member 3) with appointment & live queue data (Member 2).
 */
@Component
public class PatientClinicalFacade {

    private static final Set<String> UPCOMING_STATUSES = Set.of("BOOKED", "CHECKED_IN", "IN_QUEUE", "SERVING");

    private final RestClient medicalClient;
    private final BookingGatewayClient bookingGatewayClient;
    private final LiveQueueGatewayClient liveQueueGatewayClient;

    public PatientClinicalFacade(
            @Value("${medibee.gateway-url}") String gatewayUrl,
            BookingGatewayClient bookingGatewayClient,
            LiveQueueGatewayClient liveQueueGatewayClient) {
        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.medicalClient = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
        this.bookingGatewayClient = bookingGatewayClient;
        this.liveQueueGatewayClient = liveQueueGatewayClient;
    }

    public DashboardSnapshot loadDashboard(UUID patientId) {
        Object profile = null;
        List<Map<String, Object>> prescriptions = List.of();
        boolean medicalUnavailable = false;

        try {
            Map<?, ?> history = medicalClient.get()
                    .uri("/api/v1/medical/patients/me/history")
                    .header("X-User-Id", patientId.toString())
                    .header("X-User-Role", "PATIENT")
                    .retrieve()
                    .body(Map.class);
            if (history != null) {
                profile = history.get("profile");
                if (history.get("prescriptions") instanceof List<?> rawList) {
                    prescriptions = castMapList(rawList);
                }
            }
        } catch (Exception ex) {
            medicalUnavailable = true;
        }

        Map<String, Map<String, Object>> prescriptionByAppointment = new LinkedHashMap<>();
        for (Map<String, Object> rx : prescriptions) {
            Object apptId = rx.get("appointmentId");
            if (apptId != null) {
                prescriptionByAppointment.put(apptId.toString(), rx);
            }
        }

        List<UpcomingVisitView> upcoming = new ArrayList<>();
        List<PreviousVisitView> previous = new ArrayList<>();
        AppointmentsResult appointmentsResult = bookingGatewayClient.fetchMyAppointments(patientId);
        if (appointmentsResult.appointments() != null) {
            for (AppointmentView appt : appointmentsResult.appointments()) {
                String status = appt.status() == null ? "" : appt.status().toUpperCase();
                if (UPCOMING_STATUSES.contains(status)) {
                    LiveQueueResult queueResult = liveQueueGatewayClient.fetchLiveQueue(patientId, appt.appointmentId());
                    LiveQueueStatusView q = queueResult.status();
                    Integer ownSerial = q != null ? q.ownSerial() : null;
                    Integer nowServing = q != null ? q.nowServingSerial() : null;
                    String serialSummary = formatSerialSummary(ownSerial, nowServing, status);
                    upcoming.add(new UpcomingVisitView(
                            appt.appointmentId(),
                            appt.doctorName(),
                            appt.department(),
                            appt.date(),
                            appt.startTime() + " - " + appt.endTime(),
                            status,
                            ownSerial,
                            nowServing,
                            serialSummary));
                } else if ("COMPLETED".equals(status)) {
                    Map<String, Object> rx = prescriptionByAppointment.get(appt.appointmentId().toString());
                    String rxId = rx != null && rx.get("id") != null ? rx.get("id").toString() : null;
                    previous.add(new PreviousVisitView(
                            appt.appointmentId(),
                            appt.doctorName(),
                            appt.department(),
                            appt.date(),
                            appt.startTime() + " - " + appt.endTime(),
                            rxId));
                }
            }
        }

        return new DashboardSnapshot(
                profile,
                upcoming,
                previous,
                prescriptions,
                medicalUnavailable);
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> listOwnPrescriptions(UUID patientId) {
        try {
            List<Map<String, Object>> list = medicalClient.get()
                    .uri("/api/v1/medical/patients/{id}/prescriptions", patientId)
                    .header("X-User-Id", patientId.toString())
                    .header("X-User-Role", "PATIENT")
                    .retrieve()
                    .body(List.class);
            return list != null ? list : List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String formatSerialSummary(Integer ownSerial, Integer nowServing, String status) {
        if (ownSerial != null && nowServing != null) {
            return "আপনার সিরিয়াল " + ownSerial + " · এখন চলছে " + nowServing;
        }
        if (ownSerial != null) {
            return "আপনার সিরিয়াল " + ownSerial + " · অপেক্ষায়";
        }
        return status;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> castMapList(List<?> raw) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : raw) {
            if (item instanceof Map<?, ?> map) {
                result.add((Map<String, Object>) map);
            }
        }
        return result;
    }

    public record DashboardSnapshot(
            Object profile,
            List<UpcomingVisitView> upcomingVisits,
            List<PreviousVisitView> previousVisits,
            List<Map<String, Object>> prescriptions,
            boolean serviceUnavailable) {
    }

    public record UpcomingVisitView(
            UUID appointmentId,
            String doctorName,
            String department,
            LocalDate date,
            String timeSlot,
            String status,
            Integer ownSerial,
            Integer nowServingSerial,
            String serialSummary) {
    }

    public record PreviousVisitView(
            UUID appointmentId,
            String doctorName,
            String department,
            LocalDate date,
            String timeSlot,
            String prescriptionId) {
    }
}
