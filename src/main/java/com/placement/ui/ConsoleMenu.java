package com.placement.ui;

import com.placement.exception.AppException;
import com.placement.exception.ValidationException;
import com.placement.model.Student;
import com.placement.service.EligibilityCriteria;
import com.placement.service.EligibilityResult;
import com.placement.service.StudentService;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Scanner;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Interactive console menu for managing student placement records.
 * Keeps all output concise and safe (no stack traces, SQL, paths, or credentials).
 */
public final class ConsoleMenu {

    private static final Logger LOGGER = Logger.getLogger(ConsoleMenu.class.getName());

    private final StudentService studentService;
    private final Scanner scanner;
    private final PrintStream out;

    public ConsoleMenu(StudentService studentService, Scanner scanner, PrintStream out) {
        this.studentService = Objects.requireNonNull(studentService, "Student service must not be null.");
        this.scanner = Objects.requireNonNull(scanner, "Scanner must not be null.");
        this.out = Objects.requireNonNull(out, "Output stream must not be null.");
    }

    public void run() {
        out.println("===========================================");
        out.println("   Student Placement Management System");
        out.println("===========================================");

        while (true) {
            printMenu();
            String choice = readLine("Select an option: ");
            if (choice == null) {
                out.println("\nInput closed. Exiting.");
                return;
            }

            try {
                switch (choice.trim()) {
                    case "1" -> handleAddStudent();
                    case "2" -> handleListStudents();
                    case "3" -> handleSearchStudent();
                    case "4" -> handleUpdateStudent();
                    case "5" -> handleDeleteStudent();
                    case "6" -> handleEligibilityCheck();
                    case "7" -> handleEligibilityCriteria();
                    case "0" -> {
                        out.println("Goodbye.");
                        return;
                    }
                    default -> out.println("Invalid option. Please choose a number from 0 to 7.");
                }
            } catch (AppException ex) {
                out.println("Error: " + ex.getMessage());
            } catch (EndOfInputException ex) {
                out.println("\nInput closed. Exiting.");
                return;
            } catch (RuntimeException ex) {
                LOGGER.log(Level.SEVERE, "Unhandled error during menu action", ex);
                out.println("Error: An unexpected error occurred. Please try again.");
            }
        }
    }

    private void printMenu() {
        out.println();
        out.println("1. Add student");
        out.println("2. List all students");
        out.println("3. Search student by roll number");
        out.println("4. Update student");
        out.println("5. Delete student");
        out.println("6. Check placement eligibility");
        out.println("7. View / update eligibility criteria");
        out.println("0. Exit");
    }

    private void handleAddStudent() {
        out.println("\n--- Add Student ---");
        String rollNumber = readRequiredLine("Roll number: ");
        String fullName = readRequiredLine("Full name: ");
        String email = readRequiredLine("Email: ");
        String department = readRequiredLine("Department: ");
        int graduationYear = readInt("Graduation year (1950-2100): ");
        BigDecimal cgpa = readBigDecimal("CGPA (0.00-10.00): ");
        int activeBacklogs = readInt("Active backlogs (0+): ");

        Student saved = studentService.addStudent(
                new Student(rollNumber, fullName, email, department, graduationYear, cgpa, activeBacklogs)
        );
        out.println("Student added successfully (Roll number: " + saved.rollNumber() + ").");
    }

    private void handleListStudents() {
        out.println("\n--- All Students ---");
        List<Student> students = studentService.listStudents();
        if (students.isEmpty()) {
            out.println("No student records found.");
            return;
        }
        printStudentTable(students);
        out.println("Total students: " + students.size());
    }

    private void handleSearchStudent() {
        out.println("\n--- Search Student ---");
        String rollNumber = readRequiredLine("Roll number: ");
        Student student = studentService.findByRollNumber(rollNumber);
        printStudentDetails(student);
    }

    private void handleUpdateStudent() {
        out.println("\n--- Update Student ---");
        String rollNumber = readRequiredLine("Roll number to update: ");
        Student existing = studentService.findByRollNumber(rollNumber);

        out.println("Press Enter to keep the current value. Roll number cannot be changed.");
        String fullName = readLineWithDefault("Full name", existing.fullName());
        String email = readLineWithDefault("Email", existing.email());
        String department = readLineWithDefault("Department", existing.department());
        int graduationYear = readIntWithDefault("Graduation year", existing.graduationYear());
        BigDecimal cgpa = readBigDecimalWithDefault("CGPA", existing.cgpa());
        int activeBacklogs = readIntWithDefault("Active backlogs", existing.activeBacklogs());

        Student updated = studentService.updateStudent(
                existing.rollNumber(),
                new Student(existing.rollNumber(), fullName, email, department, graduationYear, cgpa, activeBacklogs)
        );
        out.println("Student updated successfully (Roll number: " + updated.rollNumber() + ").");
    }

    private void handleDeleteStudent() {
        out.println("\n--- Delete Student ---");
        String rollNumber = readRequiredLine("Roll number to delete: ");
        Student existing = studentService.findByRollNumber(rollNumber);
        String confirm = readRequiredLine(
                "Delete student " + existing.rollNumber() + " (" + existing.fullName() + ")? [y/N]: "
        );
        if (!confirm.equalsIgnoreCase("y") && !confirm.equalsIgnoreCase("yes")) {
            out.println("Deletion cancelled.");
            return;
        }
        studentService.deleteStudent(existing.rollNumber());
        out.println("Student deleted successfully.");
    }

    private void handleEligibilityCheck() {
        EligibilityCriteria active = studentService.getEligibilityCriteria();
        out.printf(Locale.ROOT,
                "%n--- Placement Eligibility Check (Min CGPA: %.2f, Max Backlogs: %d) ---%n",
                active.minCgpa(), active.maxActiveBacklogs());
        out.println("1. Check a single student by roll number");
        out.println("2. Check all students");
        String mode = readRequiredLine("Choose option (1-2): ");

        switch (mode) {
            case "1" -> {
                String rollNumber = readRequiredLine("Roll number: ");
                Student student = studentService.findByRollNumber(rollNumber);
                EligibilityResult result = studentService.checkEligibility(student);
                printEligibilityResult(student, result);
            }
            case "2" -> {
                List<Student> students = studentService.listStudents();
                if (students.isEmpty()) {
                    out.println("No student records found.");
                    return;
                }
                int eligibleCount = 0;
                for (Student student : students) {
                    EligibilityResult result = studentService.checkEligibility(student);
                    if (result.eligible()) {
                        eligibleCount++;
                    }
                    printEligibilityResult(student, result);
                }
                out.printf("Summary: %d eligible, %d ineligible (total %d).%n",
                        eligibleCount, students.size() - eligibleCount, students.size());
            }
            default -> out.println("Invalid option. Please choose 1 or 2.");
        }
    }

    private void handleEligibilityCriteria() {
        EligibilityCriteria current = studentService.getEligibilityCriteria();
        out.println("\n--- Eligibility Criteria ---");
        out.printf(Locale.ROOT, "Current minimum CGPA: %.2f (default: %.2f)%n",
                current.minCgpa(), EligibilityCriteria.DEFAULT_MIN_CGPA);
        out.printf("Current maximum active backlogs: %d (default: %d)%n",
                current.maxActiveBacklogs(), EligibilityCriteria.DEFAULT_MAX_ACTIVE_BACKLOGS);

        String choice = readRequiredLine("Update criteria for this session? [y/N]: ");
        if (!choice.equalsIgnoreCase("y") && !choice.equalsIgnoreCase("yes")) {
            return;
        }

        BigDecimal minCgpa = readBigDecimalWithDefault("New minimum CGPA (0.00-10.00)", current.minCgpa());
        int maxBacklogs = readIntWithDefault("New maximum active backlogs (0+)", current.maxActiveBacklogs());
        EligibilityCriteria updated = new EligibilityCriteria(minCgpa, maxBacklogs);
        studentService.updateEligibilityCriteria(updated);
        out.printf(Locale.ROOT,
                "Eligibility criteria updated for this session (Min CGPA: %.2f, Max Backlogs: %d).%n",
                updated.minCgpa(), updated.maxActiveBacklogs());
    }

    private void printStudentTable(List<Student> students) {
        String headerFormat = "%-14s %-24s %-28s %-18s %6s %6s %8s%n";
        String rowFormat = "%-14s %-24s %-28s %-18s %6d %6.2f %8d%n";
        out.printf(headerFormat, "ROLL NO", "FULL NAME", "EMAIL", "DEPARTMENT", "YEAR", "CGPA", "BACKLOGS");
        out.println("-".repeat(110));
        for (Student s : students) {
            out.printf(Locale.ROOT, rowFormat,
                    truncate(s.rollNumber(), 14),
                    truncate(s.fullName(), 24),
                    truncate(s.email(), 28),
                    truncate(s.department(), 18),
                    s.graduationYear(),
                    s.cgpa(),
                    s.activeBacklogs());
        }
    }

    private void printStudentDetails(Student s) {
        out.println("Roll number     : " + s.rollNumber());
        out.println("Full name       : " + s.fullName());
        out.println("Email           : " + s.email());
        out.println("Department      : " + s.department());
        out.println("Graduation year : " + s.graduationYear());
        out.printf(Locale.ROOT, "CGPA            : %.2f%n", s.cgpa());
        out.println("Active backlogs : " + s.activeBacklogs());
    }

    private void printEligibilityResult(Student student, EligibilityResult result) {
        String status = result.eligible() ? "ELIGIBLE" : "INELIGIBLE";
        out.printf(Locale.ROOT, "- %s (%s): %s%n", student.rollNumber(), student.fullName(), status);
        for (String reason : result.failedCriteria()) {
            out.println("    * " + reason);
        }
    }

    private String readLine(String prompt) {
        out.print(prompt);
        out.flush();
        if (!scanner.hasNextLine()) {
            return null;
        }
        return scanner.nextLine();
    }

    private String readRequiredLine(String prompt) {
        String line = readLine(prompt);
        if (line == null) {
            throw new EndOfInputException();
        }
        return line.trim();
    }

    private String readLineWithDefault(String label, String currentValue) {
        String line = readLine(label + " [" + currentValue + "]: ");
        if (line == null) {
            throw new EndOfInputException();
        }
        String trimmed = line.trim();
        return trimmed.isEmpty() ? currentValue : trimmed;
    }

    private int readInt(String prompt) {
        String raw = readRequiredLine(prompt);
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            throw new ValidationException("Expected a whole number.");
        }
    }

    private int readIntWithDefault(String label, int currentValue) {
        String raw = readLineWithDefault(label, Integer.toString(currentValue));
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            throw new ValidationException(label + " must be a whole number.");
        }
    }

    private BigDecimal readBigDecimal(String prompt) {
        String raw = readRequiredLine(prompt);
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException ex) {
            throw new ValidationException("Expected a valid decimal number.");
        }
    }

    private BigDecimal readBigDecimalWithDefault(String label, BigDecimal currentValue) {
        String raw = readLineWithDefault(label, currentValue.toPlainString());
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException ex) {
            throw new ValidationException(label + " must be a valid decimal number.");
        }
    }

    private static String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength - 3) + "...";
    }

    private static final class EndOfInputException extends RuntimeException {
    }
}
