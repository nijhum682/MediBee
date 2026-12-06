package com.medibee.webapp.directory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medibee.webapp.common.CacheConfig;
import com.medibee.webapp.common.GatewayRestClientFactory;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class DoctorDirectoryClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public DoctorDirectoryClient(
            GatewayRestClientFactory clientFactory,
            ObjectMapper objectMapper) {
        this.restClient = clientFactory.createClient();
        this.objectMapper = objectMapper;
    }

    @Cacheable(cacheNames = CacheConfig.ACTIVE_DEPARTMENTS, key = "'all'", unless = "#result == null || #result.isEmpty()")
    public List<DepartmentView> listActiveDepartments() {
        try {
            List<DepartmentView> body = restClient.get()
                    .uri("/api/v1/identity/departments")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return body != null ? body : List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }

    @Cacheable(
            cacheNames = CacheConfig.PUBLIC_DOCTORS,
            key = "T(java.util.Objects).hash(#query, #departmentId)",
            unless = "#result == null || #result.isEmpty()")
    public List<PublicDoctorSummaryView> searchPublicDoctors(String query, UUID departmentId) {
        String uri = UriComponentsBuilder.fromPath("/api/v1/identity/doctors")
                .queryParamIfPresent("q", query != null && !query.isBlank() ? Optional.of(query.trim()) : Optional.empty())
                .queryParamIfPresent("departmentId", Optional.ofNullable(departmentId))
                .toUriString();
        try {
            List<PublicDoctorSummaryView> body = restClient.get()
                    .uri(uri)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return body != null ? body : List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }

    @Cacheable(
            cacheNames = CacheConfig.PUBLIC_DOCTOR_PROFILE,
            key = "#id",
            condition = "#id != null",
            unless = "#result == null")
    public Optional<PublicDoctorProfileView> getPublicDoctorProfile(UUID id) {
        try {
            PublicDoctorProfileView body = restClient.get()
                    .uri("/api/v1/identity/doctors/{id}", id)
                    .retrieve()
                    .body(PublicDoctorProfileView.class);
            return Optional.ofNullable(body);
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    public DoctorSelfProfileView getMyProfile(String accessToken) {
        return restClient.get()
                .uri("/api/v1/identity/staff/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(DoctorSelfProfileView.class);
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTORS, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTOR_PROFILE, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.SCHEDULABLE_DOCTORS, allEntries = true)
    })
    public DoctorSelfProfileView updateMyProfile(String accessToken, DoctorProfileForm form) {
        try {
            return restClient.put()
                    .uri("/api/v1/identity/staff/me/profile")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(toProfilePayload(form))
                    .retrieve()
                    .body(DoctorSelfProfileView.class);
        } catch (HttpClientErrorException ex) {
            throw new DirectoryClientException(extractMessage(ex));
        }
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTORS, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTOR_PROFILE, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.SCHEDULABLE_DOCTORS, allEntries = true)
    })
    public ScheduleSlotView addMySchedule(String accessToken, ScheduleSlotForm form) {
        try {
            return restClient.post()
                    .uri("/api/v1/identity/staff/me/schedules")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(toSchedulePayload(form))
                    .retrieve()
                    .body(ScheduleSlotView.class);
        } catch (HttpClientErrorException ex) {
            throw new DirectoryClientException(extractMessage(ex));
        }
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTORS, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTOR_PROFILE, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.SCHEDULABLE_DOCTORS, allEntries = true)
    })
    public ScheduleSlotView toggleMySchedule(String accessToken, UUID slotId) {
        try {
            return restClient.patch()
                    .uri("/api/v1/identity/staff/me/schedules/{slotId}/toggle", slotId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(ScheduleSlotView.class);
        } catch (HttpClientErrorException ex) {
            throw new DirectoryClientException(extractMessage(ex));
        }
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTORS, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTOR_PROFILE, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.SCHEDULABLE_DOCTORS, allEntries = true)
    })
    public void deleteMySchedule(String accessToken, UUID slotId) {
        try {
            restClient.delete()
                    .uri("/api/v1/identity/staff/me/schedules/{slotId}", slotId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException ex) {
            throw new DirectoryClientException(extractMessage(ex));
        }
    }

    public List<DepartmentView> listAllDepartments(String accessToken) {
        try {
            List<DepartmentView> body = restClient.get()
                    .uri("/api/v1/identity/admin/departments")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return body != null ? body : List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }

    @CacheEvict(cacheNames = CacheConfig.ACTIVE_DEPARTMENTS, allEntries = true)
    public DepartmentView createDepartment(String accessToken, DepartmentForm form) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("name", form.getName());
            payload.put("code", form.getCode());
            payload.put("description", form.getDescription());
            return restClient.post()
                    .uri("/api/v1/identity/admin/departments")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(DepartmentView.class);
        } catch (HttpClientErrorException ex) {
            throw new DirectoryClientException(extractMessage(ex));
        }
    }

    @CacheEvict(cacheNames = CacheConfig.ACTIVE_DEPARTMENTS, allEntries = true)
    public DepartmentView updateDepartment(String accessToken, UUID id, DepartmentForm form) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("name", form.getName());
            payload.put("code", form.getCode());
            payload.put("description", form.getDescription());
            payload.put("active", form.isActive());
            return restClient.patch()
                    .uri("/api/v1/identity/admin/departments/{id}", id)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(DepartmentView.class);
        } catch (HttpClientErrorException ex) {
            throw new DirectoryClientException(extractMessage(ex));
        }
    }

    public DirectoryPolicyView getDirectoryPolicy(String accessToken) {
        try {
            DirectoryPolicyView body = restClient.get()
                    .uri("/api/v1/identity/admin/directory/policy")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(DirectoryPolicyView.class);
            return body != null ? body : new DirectoryPolicyView("SHOW_PUBLIC", Instant.now(), "system");
        } catch (Exception ex) {
            return new DirectoryPolicyView("SHOW_PUBLIC", Instant.now(), "system");
        }
    }

    public DirectoryPolicyView updateDirectoryPolicy(String accessToken, String bmdcVisibility) {
        try {
            return restClient.put()
                    .uri("/api/v1/identity/admin/directory/policy")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("bmdcVisibility", bmdcVisibility))
                    .retrieve()
                    .body(DirectoryPolicyView.class);
        } catch (HttpClientErrorException ex) {
            throw new DirectoryClientException(extractMessage(ex));
        }
    }

    public List<AdminDoctorItemView> listAdminDoctors(String accessToken) {
        try {
            List<AdminDoctorItemView> body = restClient.get()
                    .uri("/api/v1/identity/admin/doctors")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return body != null ? body : List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }

    public DoctorSelfProfileView getAdminDoctorProfile(String accessToken, UUID doctorId) {
        return restClient.get()
                .uri("/api/v1/identity/admin/doctors/{doctorId}", doctorId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(DoctorSelfProfileView.class);
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTORS, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTOR_PROFILE, key = "#doctorId"),
            @CacheEvict(cacheNames = CacheConfig.SCHEDULABLE_DOCTORS, allEntries = true)
    })
    public DoctorSelfProfileView updateAdminDoctorProfile(String accessToken, UUID doctorId, DoctorProfileForm form) {
        try {
            return restClient.put()
                    .uri("/api/v1/identity/admin/doctors/{doctorId}/profile", doctorId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(toProfilePayload(form))
                    .retrieve()
                    .body(DoctorSelfProfileView.class);
        } catch (HttpClientErrorException ex) {
            throw new DirectoryClientException(extractMessage(ex));
        }
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTORS, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTOR_PROFILE, key = "#doctorId"),
            @CacheEvict(cacheNames = CacheConfig.SCHEDULABLE_DOCTORS, allEntries = true)
    })
    public ScheduleSlotView addAdminDoctorSchedule(String accessToken, UUID doctorId, ScheduleSlotForm form) {
        try {
            return restClient.post()
                    .uri("/api/v1/identity/admin/doctors/{doctorId}/schedules", doctorId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(toSchedulePayload(form))
                    .retrieve()
                    .body(ScheduleSlotView.class);
        } catch (HttpClientErrorException ex) {
            throw new DirectoryClientException(extractMessage(ex));
        }
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTORS, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTOR_PROFILE, key = "#doctorId"),
            @CacheEvict(cacheNames = CacheConfig.SCHEDULABLE_DOCTORS, allEntries = true)
    })
    public ScheduleSlotView toggleAdminDoctorSchedule(String accessToken, UUID doctorId, UUID slotId) {
        try {
            return restClient.patch()
                    .uri("/api/v1/identity/admin/doctors/{doctorId}/schedules/{slotId}/toggle", doctorId, slotId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(ScheduleSlotView.class);
        } catch (HttpClientErrorException ex) {
            throw new DirectoryClientException(extractMessage(ex));
        }
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTORS, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTOR_PROFILE, key = "#doctorId"),
            @CacheEvict(cacheNames = CacheConfig.SCHEDULABLE_DOCTORS, allEntries = true)
    })
    public void deleteAdminDoctorSchedule(String accessToken, UUID doctorId, UUID slotId) {
        try {
            restClient.delete()
                    .uri("/api/v1/identity/admin/doctors/{doctorId}/schedules/{slotId}", doctorId, slotId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException ex) {
            throw new DirectoryClientException(extractMessage(ex));
        }
    }

    private Map<String, Object> toProfilePayload(DoctorProfileForm form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("departmentId", form.getDepartmentId());
        payload.put("specialization", form.getSpecialization());
        payload.put("title", form.getTitle());
        payload.put("qualifications", form.getQualifications());
        payload.put("bio", form.getBio());
        payload.put("experienceYears", form.getExperienceYears());
        payload.put("consultationRoom", form.getConsultationRoom());
        payload.put("consultationFee", form.getConsultationFee());
        payload.put("published", form.isPublished());
        return payload;
    }

    private Map<String, Object> toSchedulePayload(ScheduleSlotForm form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("dayOfWeek", form.getDayOfWeek() != null ? form.getDayOfWeek().name() : null);
        payload.put("startTime", form.getStartTime() != null ? form.getStartTime().toString() : null);
        payload.put("endTime", form.getEndTime() != null ? form.getEndTime().toString() : null);
        payload.put("slotDurationMinutes", form.getSlotDurationMinutes());
        payload.put("maxPatients", form.getMaxPatients());
        payload.put("room", form.getRoom());
        return payload;
    }

    private String extractMessage(HttpClientErrorException ex) {
        try {
            Map<?, ?> body = objectMapper.readValue(ex.getResponseBodyAsString(), Map.class);
            Object message = body.get("message");
            if (message != null && !message.toString().isBlank()) {
                return message.toString();
            }
        } catch (Exception ignored) {
        }
        return "Request failed (" + ex.getStatusCode().value() + ").";
    }

    public static class DirectoryClientException extends RuntimeException {
        public DirectoryClientException(String message) {
            super(message);
        }
    }

    public record DepartmentView(
            UUID id,
            String name,
            String code,
            String description,
            boolean active,
            Instant createdAt) {
    }

    public record DirectoryPolicyView(
            String bmdcVisibility,
            Instant updatedAt,
            String updatedByEmail) {
    }

    public record ScheduleSlotView(
            UUID id,
            UUID doctorId,
            DayOfWeek dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            Integer slotDurationMinutes,
            Integer maxPatients,
            String room,
            boolean active,
            Instant updatedAt) {
    }

    public record PublicDoctorSummaryView(
            UUID id,
            String fullName,
            UUID departmentId,
            String departmentName,
            String specialization,
            String title,
            String qualifications,
            Integer experienceYears,
            String consultationRoom,
            Integer consultationFee,
            String bmdcDisplay,
            boolean bmdcVisible,
            List<ScheduleSlotView> schedules) {
    }

    public record PublicDoctorProfileView(
            UUID id,
            String fullName,
            UUID departmentId,
            String departmentName,
            String specialization,
            String title,
            String qualifications,
            String bio,
            Integer experienceYears,
            String consultationRoom,
            Integer consultationFee,
            String bmdcDisplay,
            boolean bmdcVisible,
            String bmdcPolicy,
            List<ScheduleSlotView> schedules) {
    }

    public record DoctorSelfProfileView(
            UUID doctorId,
            String fullName,
            String email,
            String phone,
            String status,
            String bmdcNumber,
            UUID departmentId,
            String departmentName,
            String specialization,
            String title,
            String qualifications,
            String bio,
            Integer experienceYears,
            String consultationRoom,
            Integer consultationFee,
            boolean published,
            String hospitalBmdcPolicy,
            List<ScheduleSlotView> schedules) {
    }

    public record AdminDoctorItemView(
            UUID doctorId,
            String fullName,
            String email,
            String status,
            String bmdcNumber,
            UUID departmentId,
            String departmentName,
            String specialization,
            String title,
            boolean published,
            boolean publiclyVisible,
            int activeScheduleCount) {
    }
}
