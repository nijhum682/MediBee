package com.medibee.identitystaffservice.staff;

import com.medibee.identitystaffservice.security.JwtClaims;
import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/identity/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminStaffController {

    private final AdminStaffService adminStaffService;

    public AdminStaffController(AdminStaffService adminStaffService) {
        this.adminStaffService = adminStaffService;
    }

    @GetMapping("/staff")
    public AdminStaffListResponse listStaff(
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) StaffRole role) {
        return adminStaffService.listStaff(status, role);
    }

    @GetMapping("/staff/{id}")
    public AdminStaffDetailResponse getStaffDetail(@PathVariable UUID id) {
        return adminStaffService.getStaffDetail(id);
    }

    @PostMapping("/staff")
    public ResponseEntity<AdminStaffDetailResponse> createStaff(
            @Valid @RequestBody AdminCreateStaffRequest request,
            @AuthenticationPrincipal JwtClaims admin) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminStaffService.createStaffByAdmin(request, admin));
    }

    @PostMapping("/staff/{id}/approve")
    public AdminStaffDetailResponse approveStaff(
            @PathVariable UUID id,
            @Valid @RequestBody(required = false) AdminStaffActionRequest.ApproveRequest request,
            @AuthenticationPrincipal JwtClaims admin) {
        String note = request != null ? request.note() : null;
        return adminStaffService.approveStaff(id, note, admin);
    }

    @PostMapping("/staff/{id}/reject")
    public AdminStaffDetailResponse rejectStaff(
            @PathVariable UUID id,
            @Valid @RequestBody AdminStaffActionRequest.RejectRequest request,
            @AuthenticationPrincipal JwtClaims admin) {
        return adminStaffService.rejectStaff(id, request.reason(), admin);
    }

    @PatchMapping("/staff/{id}/status")
    public AdminStaffDetailResponse updateStaffStatus(
            @PathVariable UUID id,
            @Valid @RequestBody AdminStaffActionRequest.UpdateStatusRequest request,
            @AuthenticationPrincipal JwtClaims admin) {
        return adminStaffService.updateStatus(id, request.status(), request.reason(), admin);
    }

    @GetMapping("/audit-logs")
    public List<StaffAuditLogResponse> listAuditLogs() {
        return adminStaffService.listAuditLogs();
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return ResponseEntity.badRequest()
                .body(new ApiErrorResponse("Validation failed", errors));
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicate(DuplicateResourceException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(StaffNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(StaffNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(InvalidStatusTransitionException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidTransition(InvalidStatusTransitionException ex) {
        return ResponseEntity.badRequest()
                .body(new ApiErrorResponse(ex.getMessage()));
    }
}
