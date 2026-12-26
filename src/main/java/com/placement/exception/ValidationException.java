package com.placement.exception;

/**
 * Thrown when user input or eligibility settings fail validation.
 */
public class ValidationException extends AppException {

    public ValidationException(String userMessage) {
        super(userMessage);
    }
}
