package com.inflationshield.service;

/** Mapped to 404 by the global exception handler. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
