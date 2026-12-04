package com.medibee.identitystaffservice.directory;

import com.medibee.identitystaffservice.directory.DirectoryDtos.AdminDoctorDirectoryItem;
import com.medibee.identitystaffservice.directory.DirectoryDtos.CreateDepartmentRequest;
import com.medibee.identitystaffservice.directory.DirectoryDtos.CreateScheduleSlotRequest;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DepartmentResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DirectoryPolicyResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DoctorScheduleSlotResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DoctorSchedulesResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DoctorSelfProfileResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DoctorStatusResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.PublicDoctorProfileResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.PublicDoctorSummaryResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.UpdateDepartmentRequest;
import com.medibee.identitystaffservice.directory.DirectoryDtos.UpdateDoctorProfileRequest;
import com.medibee.identitystaffservice.security.JwtClaims;
import com.medibee.identitystaffservice.staff.AccountStatus;
import com.medibee.identitystaffservice.staff.StaffAccount;
import com.medibee.identitystaffservice.staff.StaffAccountStore;
import com.medibee.identitystaffservice.staff.StaffRole;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class DoctorDirectoryService {

    private final StaffAccountStore staffAccountStore;
    private final DepartmentStore departmentStore;
    private final DirectoryPolicyStore policyStore;
    private final DoctorProfileStore profileStore;
    private final DoctorScheduleStore scheduleStore;

    public DoctorDirectoryService(
            StaffAccountStore staffAccountStore,
            DepartmentStore departmentStore,
            DirectoryPolicyStore policyStore,
            DoctorProfileStore profileStore,
            DoctorScheduleStore scheduleStore) {
        this.staffAccountStore = staffAccountStore;
        this.departmentStore = departmentStore;
        this.policyStore = policyStore;
        this.profileStore = profileStore;
        this.scheduleStore = scheduleStore;
    }

    public List<DepartmentResponse> listDepartments(boolean includeInactive) {
        List<Department> departments = includeInactive
                ? departmentStore.findAllOrderByNameAsc()
                : departmentStore.findAllActiveOrderByNameAsc();
        return departments.stream().map(this::toDepartmentResponse).toList();
    }

    public DepartmentResponse createDepartment(CreateDepartmentRequest request) {
        String name = request.name().trim();
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (departmentStore.existsByNameIgnoreCase(name)) {
            throw new DirectoryConflictException("A department with this name already exists.");
        }
        if (departmentStore.existsByCodeIgnoreCase(code)) {
            throw new DirectoryConflictException("A department with this code already exists.");
        }
        Department saved = departmentStore.save(new Department(
                UUID.randomUUID(),
                name,
                code,
                trimToNull(request.description()),
                true,
                Instant.now()));
        return toDepartmentResponse(saved);
    }

    public DepartmentResponse updateDepartment(UUID id, UpdateDepartmentRequest request) {
        Department department = departmentStore.findById(id)
                .orElseThrow(() -> new DirectoryNotFoundException("Department not found."));
        String name = request.name().trim();
        String code = request.code().trim().toUpperCase(Locale.ROOT);

        if (!department.getName().equalsIgnoreCase(name) && departmentStore.existsByNameIgnoreCase(name)) {
            throw new DirectoryConflictException("A department with this name already exists.");
        }
        if (!department.getCode().equalsIgnoreCase(code) && departmentStore.existsByCodeIgnoreCase(code)) {
            throw new DirectoryConflictException("A department with this code already exists.");
        }

        department.setName(name);
        department.setCode(code);
        department.setDescription(trimToNull(request.description()));
        department.setActive(request.active());
        return toDepartmentResponse(departmentStore.save(department));
    }

    public DirectoryPolicyResponse getDirectoryPolicy() {
        DirectoryPolicy policy = policyStore.getOrDefault();
        return new DirectoryPolicyResponse(policy.getBmdcVisibility(), policy.getUpdatedAt(), policy.getUpdatedByEmail());
    }

    public DirectoryPolicyResponse updateDirectoryPolicy(BmdcVisibilityPolicy visibility, JwtClaims admin) {
        String actorEmail = admin != null ? admin.email() : "admin";
        DirectoryPolicy policy = policyStore.getOrDefault();
        policy.setBmdcVisibility(visibility);
        policy.setUpdatedAt(Instant.now());
        policy.setUpdatedByEmail(actorEmail);
        DirectoryPolicy saved = policyStore.save(policy);
        return new DirectoryPolicyResponse(saved.getBmdcVisibility(), saved.getUpdatedAt(), saved.getUpdatedByEmail());
    }

    public List<PublicDoctorSummaryResponse> searchPublicDoctors(String query, UUID departmentId) {
        BmdcVisibilityPolicy bmdcPolicy = policyStore.getOrDefault().getBmdcVisibility();
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);

        return staffAccountStore.findAllOrderByCreatedAtDesc().stream()
                .filter(account -> account.getRole() == StaffRole.DOCTOR)
                .filter(account -> account.getStatus() == AccountStatus.ACTIVE)
                .map(account -> buildPublicSummaryIfVisible(account, bmdcPolicy))
                .filter(java.util.Objects::nonNull)
                .filter(doc -> departmentId == null || departmentId.equals(doc.departmentId()))
                .filter(doc -> matchesQuery(doc, normalizedQuery))
                .sorted(Comparator.comparing(PublicDoctorSummaryResponse::fullName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public PublicDoctorProfileResponse getPublicDoctorProfile(UUID doctorId) {
        StaffAccount account = requireDoctorAccount(doctorId);
        DoctorProfile profile = resolveProfile(account);
        if (!isPubliclyVisible(account, profile)) {
            throw new DirectoryNotFoundException("Doctor profile is not available in the public directory.");
        }
        BmdcVisibilityPolicy bmdcPolicy = policyStore.getOrDefault().getBmdcVisibility();
        Department department = resolveDepartment(account, profile);
        List<DoctorScheduleSlotResponse> activeSchedules = getActiveSchedules(doctorId);
        String bmdcDisplay = formatBmdcForPublic(account.getBmdcNumber(), bmdcPolicy);

        return new PublicDoctorProfileResponse(
                account.getId(),
                account.getFullName(),
                department != null ? department.getId() : null,
                department != null ? department.getName() : account.getDepartment(),
                account.getSpecialization(),
                profile != null ? profile.getTitle() : null,
                profile != null ? profile.getQualifications() : null,
                profile != null ? profile.getBio() : null,
                profile != null ? profile.getExperienceYears() : null,
                profile != null ? profile.getConsultationRoom() : null,
                profile != null ? profile.getConsultationFee() : null,
                bmdcDisplay,
                bmdcDisplay != null,
                bmdcPolicy,
                activeSchedules);
    }

    public DoctorStatusResponse getDoctorStatus(UUID doctorId) {
        StaffAccount account = requireDoctorAccount(doctorId);
        DoctorProfile profile = resolveProfile(account);
        Department department = resolveDepartment(account, profile);
        boolean active = account.getStatus() == AccountStatus.ACTIVE;
        boolean published = profile == null || profile.isPublished();
        return new DoctorStatusResponse(
                account.getId(),
                account.getFullName(),
                account.getRole(),
                account.getStatus(),
                active,
                published,
                active && published,
                department != null ? department.getId() : null,
                department != null ? department.getName() : account.getDepartment(),
                account.getSpecialization());
    }

    public DoctorSchedulesResponse getPublicDoctorSchedules(UUID doctorId) {
        StaffAccount account = requireDoctorAccount(doctorId);
        DoctorProfile profile = resolveProfile(account);
        if (!isPubliclyVisible(account, profile)) {
            throw new DirectoryNotFoundException("Doctor schedules are not publicly available.");
        }
        return new DoctorSchedulesResponse(
                account.getId(),
                account.getFullName(),
                account.getStatus(),
                true,
                true,
                getActiveSchedules(doctorId));
    }

    public DoctorSelfProfileResponse getDoctorSelfProfile(UUID doctorId) {
        StaffAccount account = requireDoctorAccount(doctorId);
        DoctorProfile profile = resolveProfile(account);
        Department department = resolveDepartment(account, profile);
        BmdcVisibilityPolicy policy = policyStore.getOrDefault().getBmdcVisibility();
        List<DoctorScheduleSlotResponse> allSchedules = scheduleStore
                .findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctorId).stream()
                .map(this::toScheduleResponse)
                .toList();

        return new DoctorSelfProfileResponse(
                account.getId(),
                account.getFullName(),
                account.getEmail(),
                account.getPhone(),
                account.getStatus(),
                account.getBmdcNumber(),
                department != null ? department.getId() : null,
                department != null ? department.getName() : account.getDepartment(),
                account.getSpecialization(),
                profile != null ? profile.getTitle() : null,
                profile != null ? profile.getQualifications() : null,
                profile != null ? profile.getBio() : null,
                profile != null ? profile.getExperienceYears() : null,
                profile != null ? profile.getConsultationRoom() : null,
                profile != null ? profile.getConsultationFee() : null,
                profile == null || profile.isPublished(),
                policy,
                allSchedules);
    }

    public DoctorSelfProfileResponse updateDoctorProfile(UUID doctorId, UpdateDoctorProfileRequest request) {
        StaffAccount account = requireDoctorAccount(doctorId);
        Department department = null;
        if (request.departmentId() != null) {
            department = departmentStore.findById(request.departmentId())
                    .orElseThrow(() -> new DirectoryNotFoundException("Selected department does not exist."));
        }

        String specialization = trimToNull(request.specialization());
        if (specialization != null) {
            account.setSpecialization(specialization);
        }
        account.setDepartment(department != null ? department.getName() : null);
        staffAccountStore.save(account);

        DoctorProfile profile = profileStore.findByDoctorId(doctorId)
                .orElseGet(() -> new DoctorProfile(
                        doctorId, null, null, null, null, null, null, null, true, Instant.now()));
        profile.setDepartmentId(department != null ? department.getId() : null);
        profile.setTitle(trimToNull(request.title()));
        profile.setQualifications(trimToNull(request.qualifications()));
        profile.setBio(trimToNull(request.bio()));
        profile.setExperienceYears(request.experienceYears());
        profile.setConsultationRoom(trimToNull(request.consultationRoom()));
        profile.setConsultationFee(request.consultationFee());
        profile.setPublished(request.published());
        profile.setUpdatedAt(Instant.now());
        profileStore.save(profile);

        return getDoctorSelfProfile(doctorId);
    }

    public List<DoctorScheduleSlotResponse> listDoctorSchedules(UUID doctorId) {
        requireDoctorAccount(doctorId);
        return scheduleStore.findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctorId).stream()
                .map(this::toScheduleResponse)
                .toList();
    }

    public DoctorScheduleSlotResponse addScheduleSlot(UUID doctorId, CreateScheduleSlotRequest request) {
        requireDoctorAccount(doctorId);
        if (!request.startTime().isBefore(request.endTime())) {
            throw new InvalidScheduleException("Schedule start time must be earlier than end time.");
        }
        List<DoctorScheduleSlot> existing = scheduleStore.findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctorId);
        boolean overlaps = existing.stream()
                .filter(DoctorScheduleSlot::isActive)
                .filter(slot -> slot.getDayOfWeek() == request.dayOfWeek())
                .anyMatch(slot -> request.startTime().isBefore(slot.getEndTime())
                        && slot.getStartTime().isBefore(request.endTime()));
        if (overlaps) {
            throw new InvalidScheduleException("This schedule overlaps with an existing active slot on " + request.dayOfWeek() + ".");
        }

        DoctorScheduleSlot saved = scheduleStore.save(new DoctorScheduleSlot(
                UUID.randomUUID(),
                doctorId,
                request.dayOfWeek(),
                request.startTime(),
                request.endTime(),
                request.slotDurationMinutes(),
                request.maxPatients(),
                trimToNull(request.room()),
                true,
                Instant.now()));
        return toScheduleResponse(saved);
    }

    public DoctorScheduleSlotResponse toggleScheduleSlot(UUID doctorId, UUID slotId) {
        requireDoctorAccount(doctorId);
        DoctorScheduleSlot slot = scheduleStore.findById(slotId)
                .filter(s -> s.getDoctorId().equals(doctorId))
                .orElseThrow(() -> new DirectoryNotFoundException("Schedule slot not found."));

        boolean nextActive = !slot.isActive();
        if (nextActive) {
            boolean overlaps = scheduleStore.findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctorId).stream()
                    .filter(s -> !s.getId().equals(slotId))
                    .filter(DoctorScheduleSlot::isActive)
                    .filter(s -> s.getDayOfWeek() == slot.getDayOfWeek())
                    .anyMatch(s -> slot.getStartTime().isBefore(s.getEndTime())
                            && s.getStartTime().isBefore(slot.getEndTime()));
            if (overlaps) {
                throw new InvalidScheduleException("Cannot activate slot because it overlaps with another active slot.");
            }
        }
        slot.setActive(nextActive);
        slot.setUpdatedAt(Instant.now());
        return toScheduleResponse(scheduleStore.save(slot));
    }

    public void deleteScheduleSlot(UUID doctorId, UUID slotId) {
        requireDoctorAccount(doctorId);
        DoctorScheduleSlot slot = scheduleStore.findById(slotId)
                .filter(s -> s.getDoctorId().equals(doctorId))
                .orElseThrow(() -> new DirectoryNotFoundException("Schedule slot not found."));
        scheduleStore.deleteById(slot.getId());
    }

    public List<AdminDoctorDirectoryItem> listAllDoctorsForAdmin() {
        return staffAccountStore.findAllOrderByCreatedAtDesc().stream()
                .filter(account -> account.getRole() == StaffRole.DOCTOR)
                .map(account -> {
                    DoctorProfile profile = resolveProfile(account);
                    Department department = resolveDepartment(account, profile);
                    boolean published = profile == null || profile.isPublished();
                    int activeSlots = getActiveSchedules(account.getId()).size();
                    return new AdminDoctorDirectoryItem(
                            account.getId(),
                            account.getFullName(),
                            account.getEmail(),
                            account.getStatus(),
                            account.getBmdcNumber(),
                            department != null ? department.getId() : null,
                            department != null ? department.getName() : account.getDepartment(),
                            account.getSpecialization(),
                            profile != null ? profile.getTitle() : null,
                            published,
                            isPubliclyVisible(account, profile),
                            activeSlots);
                })
                .toList();
    }

    private PublicDoctorSummaryResponse buildPublicSummaryIfVisible(
            StaffAccount account,
            BmdcVisibilityPolicy bmdcPolicy) {
        DoctorProfile profile = resolveProfile(account);
        if (!isPubliclyVisible(account, profile)) {
            return null;
        }
        Department department = resolveDepartment(account, profile);
        String bmdcDisplay = formatBmdcForPublic(account.getBmdcNumber(), bmdcPolicy);
        List<DoctorScheduleSlotResponse> activeSchedules = getActiveSchedules(account.getId());
        return new PublicDoctorSummaryResponse(
                account.getId(),
                account.getFullName(),
                department != null ? department.getId() : null,
                department != null ? department.getName() : account.getDepartment(),
                account.getSpecialization(),
                profile != null ? profile.getTitle() : null,
                profile != null ? profile.getQualifications() : null,
                profile != null ? profile.getExperienceYears() : null,
                profile != null ? profile.getConsultationRoom() : null,
                profile != null ? profile.getConsultationFee() : null,
                bmdcDisplay,
                bmdcDisplay != null,
                activeSchedules);
    }

    private boolean isPubliclyVisible(StaffAccount account, DoctorProfile profile) {
        if (account.getRole() != StaffRole.DOCTOR || account.getStatus() != AccountStatus.ACTIVE) {
            return false;
        }
        return profile == null || profile.isPublished();
    }

    private StaffAccount requireDoctorAccount(UUID doctorId) {
        StaffAccount account = staffAccountStore.findById(doctorId)
                .orElseThrow(() -> new DirectoryNotFoundException("Doctor account not found."));
        if (account.getRole() != StaffRole.DOCTOR) {
            throw new DirectoryNotFoundException("Doctor account not found.");
        }
        return account;
    }

    private DoctorProfile resolveProfile(StaffAccount account) {
        return profileStore.findByDoctorId(account.getId()).orElse(null);
    }

    private Department resolveDepartment(StaffAccount account, DoctorProfile profile) {
        if (profile != null && profile.getDepartmentId() != null) {
            return departmentStore.findById(profile.getDepartmentId()).orElse(null);
        }
        if (account.getDepartment() != null && !account.getDepartment().isBlank()) {
            return departmentStore.findByNameIgnoreCase(account.getDepartment()).orElse(null);
        }
        return null;
    }

    private List<DoctorScheduleSlotResponse> getActiveSchedules(UUID doctorId) {
        return scheduleStore.findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctorId).stream()
                .filter(DoctorScheduleSlot::isActive)
                .map(this::toScheduleResponse)
                .toList();
    }

    private boolean matchesQuery(PublicDoctorSummaryResponse doc, String normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            return true;
        }
        return containsIgnoreCase(doc.fullName(), normalizedQuery)
                || containsIgnoreCase(doc.departmentName(), normalizedQuery)
                || containsIgnoreCase(doc.specialization(), normalizedQuery)
                || containsIgnoreCase(doc.qualifications(), normalizedQuery)
                || containsIgnoreCase(doc.title(), normalizedQuery);
    }

    private boolean containsIgnoreCase(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    static String formatBmdcForPublic(String bmdcNumber, BmdcVisibilityPolicy policy) {
        if (bmdcNumber == null || bmdcNumber.isBlank() || policy == BmdcVisibilityPolicy.HIDDEN) {
            return null;
        }
        if (policy == BmdcVisibilityPolicy.SHOW_PUBLIC) {
            return bmdcNumber;
        }
        String trimmed = bmdcNumber.trim();
        if (trimmed.length() <= 4) {
            return "••••";
        }
        String suffix = trimmed.substring(trimmed.length() - 4);
        if (trimmed.toUpperCase(Locale.ROOT).startsWith("BMDC-")) {
            return "BMDC-••••-" + suffix;
        }
        return "••••" + suffix;
    }

    private DepartmentResponse toDepartmentResponse(Department department) {
        return new DepartmentResponse(
                department.getId(),
                department.getName(),
                department.getCode(),
                department.getDescription(),
                department.isActive(),
                department.getCreatedAt());
    }

    private DoctorScheduleSlotResponse toScheduleResponse(DoctorScheduleSlot slot) {
        return new DoctorScheduleSlotResponse(
                slot.getId(),
                slot.getDoctorId(),
                slot.getDayOfWeek(),
                slot.getStartTime(),
                slot.getEndTime(),
                slot.getSlotDurationMinutes(),
                slot.getMaxPatients(),
                slot.getRoom(),
                slot.isActive(),
                slot.getUpdatedAt());
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
