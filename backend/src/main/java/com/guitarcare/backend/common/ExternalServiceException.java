package com.guitarcare.backend.common;

import org.springframework.http.HttpStatus;

/** An external system failed or is not configured. Carries an optional fallback the UI can offer. */
public class ExternalServiceException extends ApiException {
    private final String fallbackUrl;

    public ExternalServiceException(HttpStatus status, String message, String fallbackUrl) {
        super(status, message);
        this.fallbackUrl = fallbackUrl;
    }

    public String getFallbackUrl() { return fallbackUrl; }
}
