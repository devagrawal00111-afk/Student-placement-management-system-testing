package com.placement.exception;

/**
 * Thrown when required environment configuration is missing or invalid.
 */
public class ConfigurationException extends AppException {

    public ConfigurationException(String userMessage) {
        super(userMessage);
    }
}
