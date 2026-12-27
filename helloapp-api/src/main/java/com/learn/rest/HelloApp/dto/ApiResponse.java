package com.learn.rest.HelloApp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.learn.rest.HelloApp.config.TransactionContext;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

// Author: viku.agent - Lombok generates the getters/setters; @Schema feeds the generated OpenAPI spec
@Getter
@Setter
@Schema(description = "Standard response envelope returned by every Employee endpoint")
public class ApiResponse<T> {
    @Schema(description = "Unique per-request trace ID, useful for log correlation", example = "D-20260927122135-000123")
    private String transactionId;
    @Schema(description = "Human-readable description of the result", example = "Employee found successfully")
    private String message;
    @Schema(description = "Payload: an employee, a list of employees, per-field validation errors, or null")
    private T data;
    @Schema(description = "Server time when the response was generated (ISO-8601)")
    private LocalDateTime timestamp;
    @Schema(description = "HTTP status code mirrored as a string", example = "200")
    private String statusCode;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(description = "Paging metadata; present on list responses only")
    private PageInfo pagination;

    public ApiResponse(String message, T data, String statusCode, PageInfo pagination) {
        this(message, data, statusCode);
        this.pagination = pagination;
    }

    public ApiResponse(String message, T data, String statusCode) {
        this.transactionId = TransactionContext.get();
        this.message = message;
        this.timestamp = LocalDateTime.now();
        this.data = data;
        this.statusCode = statusCode;
    }
}
