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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/identity/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDoctorAssignmentController {

    private final DoctorAssignmentService assignmentService;

    public AdminDoctorAssignmentController(DoctorAssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @GetMapping("/assignments/overview")
    public DoctorManagementOverviewResponse getOverview() {
        return assignmentService.getManagementOverview();
    }

    @GetMapping("/assignments/eligible-assistants")
    public List<StaffAccountResponse> listEligibleAssistants() {
        return assignmentService.listEligibleAssistants();
    }

    @PutMapping("/doctors/{doctorId}/assignment")
    public DoctorAssignmentResponse assignOrReassignAssistant(
            @PathVariable UUID doctorId,
            @Valid @RequestBody DoctorAssignmentRequest.AssignRequest request,
            @AuthenticationPrincipal JwtClaims admin) {
        return assignmentService.assignOrReassignAssistant(
                doctorId,
                request.assistantId(),
                request.note(),
                admin);
    }

    @DeleteMapping("/doctors/{doctorId}/assignment")
    public DoctorAssignmentResponse unassignDoctor(
            @PathVariable UUID doctorId,
            @RequestParam(required = false) String note,
            @AuthenticationPrincipal JwtClaims admin) {
        return assignmentService.unassignDoctor(doctorId, note, admin);
    }

    @DeleteMapping("/assistants/{assistantId}/assignment")
    public DoctorAssignmentResponse unassignAssistant(
            @PathVariable UUID assistantId,
            @RequestParam(required = false) String note,
            @AuthenticationPrincipal JwtClaims admin) {
        return assignmentService.unassignAssistant(assistantId, note, admin);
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

    @ExceptionHandler(AssignmentConflictException.class)
    public ResponseEntity<ApiErrorResponse> handleConflict(AssignmentConflictException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler({StaffNotFoundException.class, AssignmentNotFoundException.class})
    public ResponseEntity<ApiErrorResponse> handleNotFound(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(InvalidStatusTransitionException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidTransition(InvalidStatusTransitionException ex) {
        return ResponseEntity.badRequest()
                .body(new ApiErrorResponse(ex.getMessage()));
    }
}
