package com.learn.rest.HelloApp.Controller;

import com.learn.rest.HelloApp.dto.ApiResponse;
import com.learn.rest.HelloApp.service.DuplicateEmailException;
import com.learn.rest.HelloApp.service.InvalidStatusException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Converts request validation failures into a 400 ApiResponse with per-field errors.
 *
 * @author viku.agent
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicateEmail(DuplicateEmailException ex) {
        return new ResponseEntity<>(
                new ApiResponse<>(ex.getMessage(), null, String.valueOf(HttpStatus.CONFLICT.value())),
                HttpStatus.CONFLICT);
    }

    @ExceptionHandler(InvalidStatusException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidStatus(InvalidStatusException ex) {
        return new ResponseEntity<>(
                new ApiResponse<>(ex.getMessage(), null, String.valueOf(HttpStatus.BAD_REQUEST.value())),
                HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidSort(PropertyReferenceException ex) {
        return new ResponseEntity<>(
                new ApiResponse<>("Invalid sort property: " + ex.getPropertyName(), null, String.valueOf(HttpStatus.BAD_REQUEST.value())),
                HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(fe -> errors.putIfAbsent(fe.getField(), fe.getDefaultMessage()));
        return new ResponseEntity<>(
                new ApiResponse<>("Validation failed", errors, String.valueOf(HttpStatus.BAD_REQUEST.value())),
                HttpStatus.BAD_REQUEST);
    }
}
