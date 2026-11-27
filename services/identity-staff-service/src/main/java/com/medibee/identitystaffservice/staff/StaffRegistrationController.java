package com.medibee.identitystaffservice.staff;

import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/identity/staff")
public class StaffRegistrationController {

    private final StaffRegistrationService registrationService;

    public StaffRegistrationController(StaffRegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping(value = "/doctors/register", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StaffAccountResponse> registerDoctor(
            @Valid @ModelAttribute DoctorRegistrationRequest request,
            @RequestPart(value = "documents", required = false) List<MultipartFile> documents) {
        StaffAccountResponse created = registrationService.registerDoctor(request, documents);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping(value = "/assistants/register", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StaffAccountResponse> registerAssistant(
            @Valid @ModelAttribute AssistantRegistrationRequest request,
            @RequestPart(value = "documents", required = false) List<MultipartFile> documents) {
        StaffAccountResponse created = registrationService.registerAssistant(request, documents);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/accounts/{id}/workspace")
    public StaffWorkspaceResponse accessWorkspace(@PathVariable UUID id) {
        return registrationService.accessWorkspace(id);
    }

    @PostMapping("/auth/verify")
    public StaffAccountResponse verifyCredentials(@Valid @RequestBody StaffLoginRequest request) {
        return registrationService.verifyStaffCredentials(request);
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ResponseEntity<ApiErrorResponse> handleValidation(BindException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return ResponseEntity.badRequest()
                .body(new ApiErrorResponse("Validation failed", errors));
    }

    @ExceptionHandler(InvalidDocumentException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidDocument(InvalidDocumentException ex) {
        return ResponseEntity.badRequest()
                .body(new ApiErrorResponse(ex.getMessage(), Map.of("documents", ex.getMessage())));
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicate(DuplicateResourceException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(StaffAccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(StaffAccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new ApiErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidCredentials(InvalidCredentialsException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ApiErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(StaffNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(StaffNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiErrorResponse(ex.getMessage()));
    }
}
