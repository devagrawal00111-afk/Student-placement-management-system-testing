package com.placement.web;

import com.placement.exception.AppException;
import com.placement.model.Student;
import com.placement.service.EligibilityCriteria;
import com.placement.service.EligibilityResult;
import com.placement.service.StudentService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

/**
 * Web controller for the placement dashboard, student CRUD operations,
 * eligibility checks, and session eligibility criteria.
 */
@Controller
public class StudentWebController {

    private final StudentService studentService;

    public StudentWebController(StudentService studentService) {
        this.studentService = studentService;
    }

    public record StudentRow(Student student, EligibilityResult eligibility) {
    }

    @GetMapping("/")
    public String dashboard(Model model) {
        List<Student> students = studentService.listStudents();
        List<StudentRow> rows = students.stream()
                .map(s -> new StudentRow(s, studentService.checkEligibility(s)))
                .toList();

        long eligibleCount = rows.stream().filter(r -> r.eligibility().eligible()).count();
        long ineligibleCount = rows.size() - eligibleCount;

        model.addAttribute("rows", rows);
        model.addAttribute("totalCount", rows.size());
        model.addAttribute("eligibleCount", eligibleCount);
        model.addAttribute("ineligibleCount", ineligibleCount);
        model.addAttribute("criteria", studentService.getEligibilityCriteria());
        model.addAttribute("activeNav", "dashboard");
        return "dashboard";
    }

    @GetMapping("/students")
    public String listStudents(@RequestParam(required = false) String rollNumber, Model model) {
        model.addAttribute("activeNav", "students");
        model.addAttribute("searchQuery", rollNumber == null ? "" : rollNumber.trim());

        if (rollNumber != null && !rollNumber.isBlank()) {
            try {
                Student found = studentService.findByRollNumber(rollNumber);
                model.addAttribute("rows", List.of(new StudentRow(found, studentService.checkEligibility(found))));
            } catch (AppException ex) {
                model.addAttribute("rows", List.of());
                model.addAttribute("errorMessage", ex.getMessage());
            }
            return "students";
        }

        List<StudentRow> rows = studentService.listStudents().stream()
                .map(s -> new StudentRow(s, studentService.checkEligibility(s)))
                .toList();
        model.addAttribute("rows", rows);
        return "students";
    }

    @GetMapping("/students/new")
    public String newStudentForm(Model model) {
        model.addAttribute("activeNav", "students");
        model.addAttribute("isEdit", false);
        model.addAttribute("rollNumber", "");
        model.addAttribute("fullName", "");
        model.addAttribute("email", "");
        model.addAttribute("department", "");
        model.addAttribute("graduationYear", "2026");
        model.addAttribute("cgpa", "");
        model.addAttribute("activeBacklogs", "0");
        return "student-form";
    }

    @PostMapping("/students")
    public String createStudent(
            @RequestParam(defaultValue = "") String rollNumber,
            @RequestParam(defaultValue = "") String fullName,
            @RequestParam(defaultValue = "") String email,
            @RequestParam(defaultValue = "") String department,
            @RequestParam(defaultValue = "") String graduationYear,
            @RequestParam(defaultValue = "") String cgpa,
            @RequestParam(defaultValue = "") String activeBacklogs,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        try {
            int year = parseInt(graduationYear, "Graduation year");
            BigDecimal parsedCgpa = parseDecimal(cgpa, "CGPA");
            int backlogs = parseInt(activeBacklogs, "Active backlogs");

            Student saved = studentService.addStudent(
                    new Student(rollNumber, fullName, email, department, year, parsedCgpa, backlogs)
            );
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Student added successfully (Roll number: " + saved.rollNumber() + ")."
            );
            return "redirect:/students";
        } catch (AppException ex) {
            model.addAttribute("activeNav", "students");
            model.addAttribute("isEdit", false);
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("rollNumber", rollNumber);
            model.addAttribute("fullName", fullName);
            model.addAttribute("email", email);
            model.addAttribute("department", department);
            model.addAttribute("graduationYear", graduationYear);
            model.addAttribute("cgpa", cgpa);
            model.addAttribute("activeBacklogs", activeBacklogs);
            return "student-form";
        }
    }

    @GetMapping("/students/{rollNumber}")
    public String viewStudent(@PathVariable String rollNumber, Model model, RedirectAttributes redirectAttributes) {
        try {
            Student student = studentService.findByRollNumber(rollNumber);
            model.addAttribute("student", student);
            model.addAttribute("eligibility", studentService.checkEligibility(student));
            model.addAttribute("criteria", studentService.getEligibilityCriteria());
            model.addAttribute("activeNav", "students");
            return "student-detail";
        } catch (AppException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/students";
        }
    }

    @GetMapping("/students/{rollNumber}/edit")
    public String editStudentForm(@PathVariable String rollNumber, Model model, RedirectAttributes redirectAttributes) {
        try {
            Student student = studentService.findByRollNumber(rollNumber);
            model.addAttribute("activeNav", "students");
            model.addAttribute("isEdit", true);
            model.addAttribute("rollNumber", student.rollNumber());
            model.addAttribute("fullName", student.fullName());
            model.addAttribute("email", student.email());
            model.addAttribute("department", student.department());
            model.addAttribute("graduationYear", Integer.toString(student.graduationYear()));
            model.addAttribute("cgpa", student.cgpa().toPlainString());
            model.addAttribute("activeBacklogs", Integer.toString(student.activeBacklogs()));
            return "student-form";
        } catch (AppException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/students";
        }
    }

    @PostMapping("/students/{rollNumber}")
    public String updateStudent(
            @PathVariable String rollNumber,
            @RequestParam(defaultValue = "") String fullName,
            @RequestParam(defaultValue = "") String email,
            @RequestParam(defaultValue = "") String department,
            @RequestParam(defaultValue = "") String graduationYear,
            @RequestParam(defaultValue = "") String cgpa,
            @RequestParam(defaultValue = "") String activeBacklogs,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        try {
            int year = parseInt(graduationYear, "Graduation year");
            BigDecimal parsedCgpa = parseDecimal(cgpa, "CGPA");
            int backlogs = parseInt(activeBacklogs, "Active backlogs");

            Student updated = studentService.updateStudent(
                    rollNumber,
                    new Student(rollNumber, fullName, email, department, year, parsedCgpa, backlogs)
            );
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Student updated successfully (Roll number: " + updated.rollNumber() + ")."
            );
            return "redirect:/students/" + updated.rollNumber();
        } catch (AppException ex) {
            model.addAttribute("activeNav", "students");
            model.addAttribute("isEdit", true);
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("rollNumber", rollNumber);
            model.addAttribute("fullName", fullName);
            model.addAttribute("email", email);
            model.addAttribute("department", department);
            model.addAttribute("graduationYear", graduationYear);
            model.addAttribute("cgpa", cgpa);
            model.addAttribute("activeBacklogs", activeBacklogs);
            return "student-form";
        }
    }

    @PostMapping("/students/{rollNumber}/delete")
    public String deleteStudent(@PathVariable String rollNumber, RedirectAttributes redirectAttributes) {
        try {
            studentService.deleteStudent(rollNumber);
            redirectAttributes.addFlashAttribute("successMessage", "Student deleted successfully.");
        } catch (AppException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/students";
    }

    @GetMapping("/eligibility")
    public String eligibilityReport(Model model) {
        List<StudentRow> rows = studentService.listStudents().stream()
                .map(s -> new StudentRow(s, studentService.checkEligibility(s)))
                .toList();
        long eligibleCount = rows.stream().filter(r -> r.eligibility().eligible()).count();

        model.addAttribute("rows", rows);
        model.addAttribute("totalCount", rows.size());
        model.addAttribute("eligibleCount", eligibleCount);
        model.addAttribute("ineligibleCount", rows.size() - eligibleCount);
        model.addAttribute("criteria", studentService.getEligibilityCriteria());
        model.addAttribute("activeNav", "eligibility");
        return "eligibility";
    }

    @GetMapping("/criteria")
    public String criteriaForm(Model model) {
        EligibilityCriteria current = studentService.getEligibilityCriteria();
        model.addAttribute("minCgpa", current.minCgpa().toPlainString());
        model.addAttribute("maxActiveBacklogs", Integer.toString(current.maxActiveBacklogs()));
        model.addAttribute("defaultMinCgpa", EligibilityCriteria.DEFAULT_MIN_CGPA.toPlainString());
        model.addAttribute("defaultMaxBacklogs", EligibilityCriteria.DEFAULT_MAX_ACTIVE_BACKLOGS);
        model.addAttribute("activeNav", "criteria");
        return "criteria";
    }

    @PostMapping("/criteria")
    public String updateCriteria(
            @RequestParam(defaultValue = "") String minCgpa,
            @RequestParam(defaultValue = "") String maxActiveBacklogs,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        try {
            BigDecimal parsedCgpa = parseDecimal(minCgpa, "Minimum CGPA");
            int parsedBacklogs = parseInt(maxActiveBacklogs, "Maximum active backlogs");
            EligibilityCriteria updated = new EligibilityCriteria(parsedCgpa, parsedBacklogs);
            studentService.updateEligibilityCriteria(updated);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    String.format(
                            "Eligibility criteria updated for this session (Min CGPA: %.2f, Max Backlogs: %d).",
                            updated.minCgpa(),
                            updated.maxActiveBacklogs()
                    )
            );
            return "redirect:/criteria";
        } catch (AppException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("minCgpa", minCgpa);
            model.addAttribute("maxActiveBacklogs", maxActiveBacklogs);
            model.addAttribute("defaultMinCgpa", EligibilityCriteria.DEFAULT_MIN_CGPA.toPlainString());
            model.addAttribute("defaultMaxBacklogs", EligibilityCriteria.DEFAULT_MAX_ACTIVE_BACKLOGS);
            model.addAttribute("activeNav", "criteria");
            return "criteria";
        }
    }

    private static int parseInt(String raw, String label) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw new com.placement.exception.ValidationException(label + " must be a whole number.");
        }
    }

    private static BigDecimal parseDecimal(String raw, String label) {
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            throw new com.placement.exception.ValidationException(label + " must be a valid decimal number.");
        }
    }
}
