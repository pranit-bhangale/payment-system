package org.banking.payment.api.advice;

import org.banking.payment.api.dto.ApiError;
import org.banking.payment.domain.exception.GatewayUnavailableException;
import org.banking.payment.domain.exception.IdempotencyConflictException;
import org.banking.payment.domain.exception.InvalidStateTransitionException;
import org.banking.payment.domain.exception.ResourceNotFoundException;
import org.banking.payment.domain.exception.SignatureVerificationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(SignatureVerificationException.class)
    public ResponseEntity<ApiError> handleSignatureError(SignatureVerificationException ex) {
        return build(HttpStatus.UNAUTHORIZED, "INVALID_SIGNATURE", ex.getMessage());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler({IdempotencyConflictException.class, InvalidStateTransitionException.class,
            ObjectOptimisticLockingFailureException.class})
    public ResponseEntity<ApiError> handleConflict(RuntimeException ex) {
        return build(HttpStatus.CONFLICT, "CONFLICT", ex.getMessage());
    }

    @ExceptionHandler(GatewayUnavailableException.class)
    public ResponseEntity<ApiError> handleGatewayUnavailable(GatewayUnavailableException ex) {
        return build(HttpStatus.BAD_GATEWAY, "GATEWAY_UNAVAILABLE", ex.getMessage());
    }

    @ExceptionHandler({IllegalArgumentException.class})
    public ResponseEntity<ApiError> handleBadRequest(IllegalArgumentException ex) {
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(ApiError.builder()
                .code(code)
                .message(message)
                .timestamp(Instant.now())
                .build());
    }
}
