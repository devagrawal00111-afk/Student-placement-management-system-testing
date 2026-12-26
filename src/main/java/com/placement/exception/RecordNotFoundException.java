package com.placement.exception;

/**
 * Thrown when a requested student record does not exist.
 */
public class RecordNotFoundException extends AppException {

    public RecordNotFoundException(String userMessage) {
        super(userMessage);
    }
}
