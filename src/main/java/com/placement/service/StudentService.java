package com.placement.service;

import com.placement.dao.StudentRepository;
import com.placement.exception.RecordNotFoundException;
import com.placement.model.Student;
import com.placement.validation.StudentValidator;

import java.util.List;
import java.util.Objects;

/**
 * Coordinates input validation, persistence operations, and eligibility evaluation.
 */
public final class StudentService {

    private final StudentRepository repository;
    private final EligibilityService eligibilityService;

    public StudentService(StudentRepository repository, EligibilityService eligibilityService) {
        this.repository = Objects.requireNonNull(repository, "Student repository must not be null.");
        this.eligibilityService = Objects.requireNonNull(eligibilityService, "Eligibility service must not be null.");
    }

    public Student addStudent(Student input) {
        Student validated = StudentValidator.validateAndNormalize(input);
        repository.add(validated);
        return validated;
    }

    public List<Student> listStudents() {
        return repository.findAll();
    }

    public Student findByRollNumber(String rawRollNumber) {
        String rollNumber = StudentValidator.normalizeRollNumber(rawRollNumber);
        return repository.findByRollNumber(rollNumber)
                .orElseThrow(() -> new RecordNotFoundException("No student found with that roll number."));
    }

    public Student updateStudent(String rawRollNumber, Student updatedInput) {
        String rollNumber = StudentValidator.normalizeRollNumber(rawRollNumber);
        Student candidate = new Student(
                rollNumber,
                updatedInput.fullName(),
                updatedInput.email(),
                updatedInput.department(),
                updatedInput.graduationYear(),
                updatedInput.cgpa(),
                updatedInput.activeBacklogs()
        );
        Student validated = StudentValidator.validateAndNormalize(candidate);
        boolean updated = repository.update(rollNumber, validated);
        if (!updated) {
            throw new RecordNotFoundException("No student found with that roll number.");
        }
        return validated;
    }

    public void deleteStudent(String rawRollNumber) {
        String rollNumber = StudentValidator.normalizeRollNumber(rawRollNumber);
        boolean deleted = repository.deleteByRollNumber(rollNumber);
        if (!deleted) {
            throw new RecordNotFoundException("No student found with that roll number.");
        }
    }

    public EligibilityResult checkEligibility(Student student) {
        return eligibilityService.evaluate(student);
    }

    public EligibilityCriteria getEligibilityCriteria() {
        return eligibilityService.getCriteria();
    }

    public void updateEligibilityCriteria(EligibilityCriteria criteria) {
        eligibilityService.updateCriteria(criteria);
    }
}
