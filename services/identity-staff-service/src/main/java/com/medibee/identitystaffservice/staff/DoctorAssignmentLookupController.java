package com.medibee.identitystaffservice.staff;

import com.medibee.identitystaffservice.security.JwtClaims;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/identity")
public class DoctorAssignmentLookupController {

    private final DoctorAssignmentService assignmentService;

    public DoctorAssignmentLookupController(DoctorAssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @GetMapping("/assignments")
    public List<DoctorAssignmentResponse> listActiveAssignments() {
        return assignmentService.listAllActiveAssignments();
    }

    @GetMapping("/assignments/doctors/{doctorId}")
    public DoctorAssignmentResponse getActiveAssignmentByDoctor(@PathVariable UUID doctorId) {
        return assignmentService.getActiveAssignmentByDoctor(doctorId);
    }

    @GetMapping("/assignments/assistants/{assistantId}")
    public DoctorAssignmentResponse getActiveAssignmentByAssistant(@PathVariable UUID assistantId) {
        return assignmentService.getActiveAssignmentByAssistant(assistantId);
    }

    @GetMapping("/staff/me/assignment")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ASSISTANT')")
    public DoctorAssignmentResponse getMyAssignment(@AuthenticationPrincipal JwtClaims staff) {
        return assignmentService.getMyAssignment(staff);
    }

    @ExceptionHandler({StaffNotFoundException.class, AssignmentNotFoundException.class})
    public ResponseEntity<ApiErrorResponse> handleNotFound(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(InvalidStatusTransitionException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalid(InvalidStatusTransitionException ex) {
        return ResponseEntity.badRequest()
                .body(new ApiErrorResponse(ex.getMessage()));
    }
}
