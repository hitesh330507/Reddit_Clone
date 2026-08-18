package com.redditclone.community.dto;

import org.springframework.http.HttpStatus;
import java.time.Instant;

public record ApiResponse<T>(
    boolean success,
    int statusCode,
    String status,
    String code,
    String message,
    T data,
    Instant timestamp
) {
    public static <T> ApiResponse<T> success(HttpStatus status, String code, String message, T data) {
        return new ApiResponse<>(
            true,
            status.value(),
            status.name(),
            code,
            message,
            data,
            Instant.now()
        );
    }

    public static <T> ApiResponse<T> ok(String code, String message, T data) {
        return success(HttpStatus.OK, code, message, data);
    }

    public static <T> ApiResponse<T> created(String code, String message, T data) {
        return success(HttpStatus.CREATED, code, message, data);
    }

    public static <T> ApiResponse<T> error(HttpStatus status, String code, String message) {
        return new ApiResponse<>(
            false,
            status.value(),
            status.name(),
            code,
            message,
            null,
            Instant.now()
        );
    }
}
