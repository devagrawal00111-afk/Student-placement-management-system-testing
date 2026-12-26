package com.placement.service;

import com.placement.exception.ConfigurationException;
import com.placement.exception.ValidationException;
import com.placement.model.Student;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EligibilityTest {

    @Test
    void loadsDefaultsWhenEnvUnset() {
        EligibilityCriteria criteria = EligibilityCriteria.fromLookup(key -> null);
        assertEquals(new BigDecimal("6.50"), criteria.minCgpa());
        assertEquals(0, criteria.maxActiveBacklogs());
    }

    @Test
    void loadsConfiguredThresholdsFromEnv() {
        Map<String, String> env = Map.of(
                EligibilityCriteria.ENV_MIN_CGPA, "7.25",
                EligibilityCriteria.ENV_MAX_BACKLOGS, "1"
        );

        EligibilityCriteria criteria = EligibilityCriteria.fromLookup(env::get);
        assertEquals(new BigDecimal("7.25"), criteria.minCgpa());
        assertEquals(1, criteria.maxActiveBacklogs());
    }

    @Test
    void rejectsInvalidEnvValues() {
        assertThrows(ConfigurationException.class, () ->
                EligibilityCriteria.fromLookup(Map.of(EligibilityCriteria.ENV_MIN_CGPA, "11.0")::get));
        assertThrows(ConfigurationException.class, () ->
                EligibilityCriteria.fromLookup(Map.of(EligibilityCriteria.ENV_MIN_CGPA, "abc")::get));
        assertThrows(ConfigurationException.class, () ->
                EligibilityCriteria.fromLookup(Map.of(EligibilityCriteria.ENV_MAX_BACKLOGS, "-2")::get));
        assertThrows(ConfigurationException.class, () ->
                EligibilityCriteria.fromLookup(Map.of(EligibilityCriteria.ENV_MAX_BACKLOGS, "two")::get));
    }

    @Test
    void rejectsInvalidDirectCriteria() {
        assertThrows(ValidationException.class, () ->
                new EligibilityCriteria(new BigDecimal("-0.1"), 0));
        assertThrows(ValidationException.class, () ->
                new EligibilityCriteria(new BigDecimal("7.0"), -1));
    }

    @Test
    void evaluatesEligibleAndExplainsEachFailedCriterion() {
        EligibilityService service = new EligibilityService(new EligibilityCriteria(new BigDecimal("7.00"), 1));

        Student eligible = new Student("CS01", "Student One", "s1@example.edu", "CSE", 2026, new BigDecimal("7.00"), 1);
        EligibilityResult ok = service.evaluate(eligible);
        assertTrue(ok.eligible());
        assertTrue(ok.failedCriteria().isEmpty());

        Student failsBoth = new Student("CS02", "Student Two", "s2@example.edu", "ECE", 2026, new BigDecimal("6.20"), 3);
        EligibilityResult failed = service.evaluate(failsBoth);
        assertFalse(failed.eligible());
        assertEquals(2, failed.failedCriteria().size());
        assertTrue(failed.failedCriteria().get(0).contains("CGPA 6.20"));
        assertTrue(failed.failedCriteria().get(1).contains("Active backlogs (3)"));
    }
}
