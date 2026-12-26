package com.placement.validation;

import com.placement.exception.ValidationException;
import com.placement.model.Student;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StudentValidatorTest {

    @Test
    void normalizesValidStudent() {
        Student raw = new Student(
                "  cs2026_01  ",
                "  Asha   Verma ",
                "  Asha.Verma@Example.EDU ",
                "  Computer   Science ",
                2026,
                new BigDecimal("8.7"),
                0
        );

        Student normalized = StudentValidator.validateAndNormalize(raw);

        assertEquals("CS2026_01", normalized.rollNumber());
        assertEquals("Asha Verma", normalized.fullName());
        assertEquals("asha.verma@example.edu", normalized.email());
        assertEquals("Computer Science", normalized.department());
        assertEquals(2026, normalized.graduationYear());
        assertEquals(new BigDecimal("8.70"), normalized.cgpa());
        assertEquals(0, normalized.activeBacklogs());
    }

    @Test
    void rejectsInvalidFieldsWithClearMessages() {
        Student invalid = new Student(
                "!",
                "A",
                "not-an-email",
                "X",
                1900,
                new BigDecimal("10.50"),
                -1
        );

        ValidationException ex = assertThrows(
                ValidationException.class,
                () -> StudentValidator.validateAndNormalize(invalid)
        );

        String message = ex.getMessage();
        assertTrue(message.contains("Roll number"));
        assertTrue(message.contains("Full name"));
        assertTrue(message.contains("Email"));
        assertTrue(message.contains("Department"));
        assertTrue(message.contains("Graduation year"));
        assertTrue(message.contains("CGPA"));
        assertTrue(message.contains("Active backlogs"));
    }

    @Test
    void rejectsCgpaWithMoreThanTwoDecimalPlaces() {
        Student invalid = new Student(
                "CS01",
                "Rohan Das",
                "rohan@example.edu",
                "CSE",
                2027,
                new BigDecimal("7.125"),
                0
        );

        ValidationException ex = assertThrows(
                ValidationException.class,
                () -> StudentValidator.validateAndNormalize(invalid)
        );
        assertTrue(ex.getMessage().contains("at most 2 decimal places"));
    }

    @Test
    void studentToStringRedactsPersonalData() {
        Student student = new Student(
                "CS2026001",
                "Asha Verma",
                "asha.verma@example.edu",
                "CSE",
                2026,
                new BigDecimal("9.10"),
                0
        );

        String rendered = student.toString();
        assertFalse(rendered.contains("CS2026001"));
        assertFalse(rendered.contains("Asha Verma"));
        assertFalse(rendered.contains("asha.verma@example.edu"));
    }
}
