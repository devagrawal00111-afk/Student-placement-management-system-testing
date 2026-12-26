package com.placement.exception;

/**
 * Base exception whose message is safe to display to end users.
 */
public class AppException extends RuntimeException {

    public AppException(String userMessage) {
        super(userMessage);
    }

    public AppException(String userMessage, Throwable cause) {
        super(userMessage, cause);
    }
}
