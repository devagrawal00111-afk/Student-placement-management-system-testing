package com.placement.exception;

/**
 * Thrown when a database operation fails for reasons outside user input validation.
 */
public class DataAccessException extends AppException {

    public DataAccessException(String userMessage) {
        super(userMessage);
    }

    public DataAccessException(String userMessage, Throwable cause) {
        super(userMessage, cause);
    }
}
