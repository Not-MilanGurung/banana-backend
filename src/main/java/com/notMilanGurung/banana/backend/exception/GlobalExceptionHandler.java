package com.notMilanGurung.banana.backend.exception;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jakarta.validation.ConstraintViolationException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Map<String, Object>> handleConstraintViolation(ConstraintViolationException ex) {
        Map<String, Object> response = new HashMap<>();

        // Extract readable messages from violations
        String errors = ex.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .collect(Collectors.joining(", "));

        response.put("error", "Validation Failed");
        response.put("message", errors);

        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }


    /**
     * Catches validation failures on query parameters (e.g., @Size, @Pattern)
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        Map<String, Object> response = new HashMap<>();

        String errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));

        response.put("error", "Validation Failed");
        response.put("message", errors);

        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    /**
     * Catches invalid enum values or wrong data types passed into parameters
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        Map<String, Object> response = new HashMap<>();

        String message = String.format("Parameter '%s' has an invalid value: '%s'. Please provide a valid value.",
                ex.getName(), ex.getValue());

        response.put("error", "Invalid Parameter Value");
        response.put("message", message);

        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessError(AccessDeniedException ex) {
        Map<String, Object> response = new HashMap<>();
        response.put("error", "Access denied");
        response.put("message", "You don't have the authorization to access this route");

        return new ResponseEntity<>(response, HttpStatus.FORBIDDEN);
    }

    /**
     * Catches custom exceptions
     */
    @ExceptionHandler(ErrorResponse.class)
    public ResponseEntity<Map<String, Object>> handleError(ErrorResponse ex) {
        Map<String, Object> response = new HashMap<>();

        response.put("error", "Error Encountered");
        response.put("message", ex.getMessage());

        return new ResponseEntity<>(response, ex.getStatusCode());
    }

    /**
     * Catches business logic RuntimeExceptions and returns a clean 400 response to
     * the user.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleRuntimeException(Exception ex) {
        System.err.println(ex.getMessage());
        Map<String, Object> response = new HashMap<>();
        response.put("error", "Internal Server Error");
        response.put("message", "Please try again later or contact the admin");

        return new ResponseEntity<>(response, HttpStatus.INTERNAL_SERVER_ERROR);
    }

}
