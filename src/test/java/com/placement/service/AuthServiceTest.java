package com.placement.service;

import com.placement.dao.UserRepository;
import com.placement.exception.DuplicateRecordException;
import com.placement.exception.ValidationException;
import com.placement.model.AppUser;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    @Test
    void registersNormalizedUserWithBcryptHashAndSuppressesDuplicate() {
        Map<String, AppUser> store = new ConcurrentHashMap<>();
        AtomicInteger idSeq = new AtomicInteger();

        UserRepository repo = new UserRepository() {
            @Override
            public void create(String fullName, String email, String passwordHash, String role) {
                AppUser user = new AppUser(idSeq.incrementAndGet(), fullName, email, passwordHash, role);
                if (store.putIfAbsent(email, user) != null) {
                    throw new DuplicateRecordException("Duplicate email");
                }
            }

            @Override
            public Optional<AppUser> findByEmail(String email) {
                return Optional.ofNullable(store.get(email));
            }
        };

        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
        AuthService authService = new AuthService(repo, encoder);

        authService.register("  Priya   Patel ", "  Priya.Patel@Example.EDU ", "StrongPass123!");
        AppUser saved = repo.findByEmail("priya.patel@example.edu").orElseThrow();
        assertEquals("Priya Patel", saved.fullName());
        assertEquals("USER", saved.role());
        assertTrue(encoder.matches("StrongPass123!", saved.passwordHash()));
        assertFalse(saved.passwordHash().contains("StrongPass123!"));

        // Duplicate registration must NOT leak whether the email is already registered.
        assertDoesNotThrow(() ->
                authService.register("Another Person", "priya.patel@example.edu", "DifferentPass456!")
        );
        assertEquals(1, store.size());

        // AppUser.toString() must not leak PII or password hash.
        String rendered = saved.toString();
        assertFalse(rendered.contains("Priya"));
        assertFalse(rendered.contains("priya.patel@example.edu"));
        assertFalse(rendered.contains(saved.passwordHash()));
    }

    @Test
    void rejectsWeakOrInvalidSignupInput() {
        UserRepository noopRepo = new UserRepository() {
            @Override
            public void create(String fullName, String email, String passwordHash, String role) {
                throw new AssertionError("Should not persist invalid user");
            }

            @Override
            public Optional<AppUser> findByEmail(String email) {
                return Optional.empty();
            }
        };

        AuthService authService = new AuthService(noopRepo, new BCryptPasswordEncoder(4));
        ValidationException ex = assertThrows(
                ValidationException.class,
                () -> authService.register("A", "bad-email", "short")
        );
        assertTrue(ex.getMessage().contains("Full name"));
        assertTrue(ex.getMessage().contains("Email"));
        assertTrue(ex.getMessage().contains("Password"));
    }
}
