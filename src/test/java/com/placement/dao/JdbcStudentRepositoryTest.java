package com.placement.dao;

import com.placement.exception.DataAccessException;
import com.placement.exception.DuplicateRecordException;
import com.placement.exception.ValidationException;
import com.placement.model.Student;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcStudentRepositoryTest {

    private static final Student SAMPLE = new Student(
            "CS2026001",
            "Asha Verma",
            "asha.verma@example.edu",
            "CSE",
            2026,
            new BigDecimal("8.90"),
            0
    );

    @Test
    void usesPreparedStatementAndClosesAllJdbcResources() {
        AtomicBoolean connClosed = new AtomicBoolean();
        AtomicBoolean psClosed = new AtomicBoolean();
        AtomicBoolean rsClosed = new AtomicBoolean();
        AtomicBoolean hasReturnedRow = new AtomicBoolean();
        Map<Integer, Object> boundParams = new HashMap<>();

        ResultSet rs = (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(),
                new Class<?>[]{ResultSet.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "next" -> hasReturnedRow.compareAndSet(false, true);
                    case "getString" -> switch ((String) args[0]) {
                        case "roll_number" -> SAMPLE.rollNumber();
                        case "full_name" -> SAMPLE.fullName();
                        case "email" -> SAMPLE.email();
                        case "department" -> SAMPLE.department();
                        default -> null;
                    };
                    case "getInt" -> switch ((String) args[0]) {
                        case "graduation_year" -> SAMPLE.graduationYear();
                        case "active_backlogs" -> SAMPLE.activeBacklogs();
                        default -> 0;
                    };
                    case "getBigDecimal" -> SAMPLE.cgpa();
                    case "close" -> {
                        rsClosed.set(true);
                        yield null;
                    }
                    default -> defaultValue(method.getReturnType());
                }
        );

        PreparedStatement ps = (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(),
                new Class<?>[]{PreparedStatement.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "setString", "setInt", "setBigDecimal" -> {
                        boundParams.put((Integer) args[0], args[1]);
                        yield null;
                    }
                    case "executeQuery" -> rs;
                    case "close" -> {
                        psClosed.set(true);
                        yield null;
                    }
                    default -> defaultValue(method.getReturnType());
                }
        );

        Connection conn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "prepareStatement" -> {
                        String sql = (String) args[0];
                        assertFalse(sql.contains(SAMPLE.rollNumber()));
                        assertTrue(sql.contains("?"));
                        yield ps;
                    }
                    case "close" -> {
                        connClosed.set(true);
                        yield null;
                    }
                    default -> defaultValue(method.getReturnType());
                }
        );

        JdbcStudentRepository repo = new JdbcStudentRepository(() -> conn);
        Optional<Student> found = repo.findByRollNumber(SAMPLE.rollNumber());

        assertTrue(found.isPresent());
        assertEquals(SAMPLE, found.get());
        assertEquals(SAMPLE.rollNumber(), boundParams.get(1));
        assertTrue(rsClosed.get(), "ResultSet must be closed");
        assertTrue(psClosed.get(), "PreparedStatement must be closed");
        assertTrue(connClosed.get(), "Connection must be closed");
    }

    @Test
    void translatesDuplicateRollNumberErrorSafely() {
        SQLException sqlEx = new SQLException(
                "Duplicate entry 'CS2026001' for key 'students.uk_students_roll_number'",
                "23000",
                1062
        );
        JdbcStudentRepository repo = failingRepo(sqlEx);

        DuplicateRecordException ex = assertThrows(DuplicateRecordException.class, () -> repo.add(SAMPLE));
        assertEquals("A student with that roll number already exists.", ex.getMessage());
        assertFalse(ex.getMessage().contains("uk_students_roll_number"));
        assertFalse(ex.getMessage().contains("CS2026001"));
    }

    @Test
    void translatesDuplicateEmailErrorSafely() {
        SQLException sqlEx = new SQLException(
                "Duplicate entry 'asha.verma@example.edu' for key 'students.uk_students_email'",
                "23000",
                1062
        );
        JdbcStudentRepository repo = failingRepo(sqlEx);

        DuplicateRecordException ex = assertThrows(DuplicateRecordException.class, () -> repo.add(SAMPLE));
        assertEquals("A student with that email address already exists.", ex.getMessage());
        assertFalse(ex.getMessage().contains("asha.verma@example.edu"));
    }

    @Test
    void translatesCheckConstraintAndConnectionErrorsSafely() {
        JdbcStudentRepository checkFail = failingRepo(
                new SQLException("Check constraint 'chk_students_cgpa' is violated.", "HY000", 3819)
        );
        ValidationException valEx = assertThrows(ValidationException.class, () -> checkFail.add(SAMPLE));
        assertFalse(valEx.getMessage().contains("chk_students_cgpa"));

        JdbcStudentRepository connFail = failingRepo(
                new SQLException("Communications link failure with db.secret.internal:3306", "08S01", 2003)
        );
        DataAccessException dataEx = assertThrows(DataAccessException.class, connFail::findAll);
        assertFalse(dataEx.getMessage().contains("db.secret.internal"));
        assertFalse(dataEx.getMessage().contains("3306"));
    }

    private static JdbcStudentRepository failingRepo(SQLException toThrow) {
        return new JdbcStudentRepository(() -> {
            throw toThrow;
        });
    }

    private static Object defaultValue(Class<?> returnType) {
        if (!returnType.isPrimitive()) {
            return null;
        }
        if (returnType == boolean.class) {
            return false;
        }
        if (returnType == int.class) {
            return 0;
        }
        if (returnType == long.class) {
            return 0L;
        }
        return 0;
    }
}
