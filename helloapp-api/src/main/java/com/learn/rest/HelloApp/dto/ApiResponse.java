package com.learn.rest.HelloApp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.learn.rest.HelloApp.config.TransactionContext;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

// Author: viku.agent - Lombok generates the getters/setters
@Getter
@Setter
public class ApiResponse<T> {
    private String transactionId;
    private String message;
    private T data;
    private LocalDateTime timestamp;
    private String statusCode;
    @JsonInclude(JsonInclude.Include.NON_NULL)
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
