package com.placement.service;

import java.util.List;

/**
 * Outcome of evaluating a student against placement eligibility criteria.
 */
public record EligibilityResult(boolean eligible, List<String> failedCriteria) {

    public EligibilityResult {
        failedCriteria = List.copyOf(failedCriteria);
    }
}
