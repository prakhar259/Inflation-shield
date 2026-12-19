package com.inflationshield.controller;

import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.Map;

/** The JSON body of every error the API returns. */
public record ErrorResponse(int status, String error, String message, String path, Instant timestamp,
                            Map<String, String> fieldErrors) {

    public static ErrorResponse of(HttpStatus status, String message, String path) {
        return new ErrorResponse(status.value(), status.getReasonPhrase(), message, path, Instant.now(), Map.of());
    }

    public static ErrorResponse of(HttpStatus status, String message, String path, Map<String, String> fieldErrors) {
        return new ErrorResponse(status.value(), status.getReasonPhrase(), message, path, Instant.now(), fieldErrors);
    }
}
