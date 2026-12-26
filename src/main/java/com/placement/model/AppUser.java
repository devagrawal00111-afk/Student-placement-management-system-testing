package com.placement.model;

/**
 * Immutable representation of an authenticated web application user.
 * Redacts personal data and password hashes in {@link #toString()}.
 */
public record AppUser(
        long id,
        String fullName,
        String email,
        String passwordHash,
        String role
) {
    @Override
    public String toString() {
        return "AppUser[redacted]";
    }
}
