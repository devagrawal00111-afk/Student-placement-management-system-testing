package com.placement.exception;

/**
 * Thrown when inserting or updating a record violates a uniqueness constraint.
 */
public class DuplicateRecordException extends AppException {

    public DuplicateRecordException(String userMessage) {
        super(userMessage);
    }
}
