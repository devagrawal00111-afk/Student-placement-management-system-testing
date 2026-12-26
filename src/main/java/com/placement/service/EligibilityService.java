package com.placement.service;

import com.placement.model.Student;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Evaluates whether a student meets configurable placement eligibility thresholds.
 */
public final class EligibilityService {

    private volatile EligibilityCriteria criteria;

    public EligibilityService(EligibilityCriteria initialCriteria) {
        this.criteria = Objects.requireNonNull(initialCriteria, "Eligibility criteria must not be null.");
    }

    public EligibilityCriteria getCriteria() {
        return criteria;
    }

    public void updateCriteria(EligibilityCriteria newCriteria) {
        this.criteria = Objects.requireNonNull(newCriteria, "Eligibility criteria must not be null.");
    }

    public EligibilityResult evaluate(Student student) {
        Objects.requireNonNull(student, "Student must not be null.");
        EligibilityCriteria active = this.criteria;
        List<String> failed = new ArrayList<>();

        if (student.cgpa().compareTo(active.minCgpa()) < 0) {
            failed.add(String.format(
                    "CGPA %.2f is below the minimum required %.2f.",
                    student.cgpa(),
                    active.minCgpa()
            ));
        }

        if (student.activeBacklogs() > active.maxActiveBacklogs()) {
            failed.add(String.format(
                    "Active backlogs (%d) exceed the maximum allowed (%d).",
                    student.activeBacklogs(),
                    active.maxActiveBacklogs()
            ));
        }

        return new EligibilityResult(failed.isEmpty(), failed);
    }
}
