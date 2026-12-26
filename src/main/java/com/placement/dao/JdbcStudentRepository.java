package com.placement.dao;

import com.placement.exception.DataAccessException;
import com.placement.exception.DuplicateRecordException;
import com.placement.exception.ValidationException;
import com.placement.model.Student;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLNonTransientConnectionException;
import java.sql.SQLTransientConnectionException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of {@link StudentRepository} using MySQL and PreparedStatements.
 */
public final class JdbcStudentRepository implements StudentRepository {

    private static final Logger LOGGER = Logger.getLogger(JdbcStudentRepository.class.getName());

    private static final int MYSQL_DUPLICATE_KEY = 1062;
    private static final int MYSQL_ACCESS_DENIED_DB = 1044;
    private static final int MYSQL_ACCESS_DENIED_USER = 1045;
    private static final int MYSQL_DATA_TOO_LONG = 1406;
    private static final int MYSQL_CHECK_VIOLATION = 3819;
    private static final int MYSQL_CONNECTION_LOCAL = 2002;
    private static final int MYSQL_CONNECTION_HOST = 2003;
    private static final int MYSQL_SERVER_GONE = 2006;
    private static final int MYSQL_LOST_CONNECTION = 2013;

    private static final String SQL_INSERT = """
            INSERT INTO students (roll_number, full_name, email, department, graduation_year, cgpa, active_backlogs)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_SELECT_ALL = """
            SELECT roll_number, full_name, email, department, graduation_year, cgpa, active_backlogs
            FROM students
            ORDER BY roll_number ASC
            """;

    private static final String SQL_SELECT_BY_ROLL = """
            SELECT roll_number, full_name, email, department, graduation_year, cgpa, active_backlogs
            FROM students
            WHERE roll_number = ?
            """;

    private static final String SQL_UPDATE = """
            UPDATE students
            SET full_name = ?, email = ?, department = ?, graduation_year = ?, cgpa = ?, active_backlogs = ?
            WHERE roll_number = ?
            """;

    private static final String SQL_DELETE = """
            DELETE FROM students
            WHERE roll_number = ?
            """;

    private final ConnectionProvider connectionProvider;

    public JdbcStudentRepository(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "Connection provider must not be null.");
    }

    @Override
    public void add(Student student) {
        Objects.requireNonNull(student, "Student must not be null.");
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {

            ps.setString(1, student.rollNumber());
            ps.setString(2, student.fullName());
            ps.setString(3, student.email());
            ps.setString(4, student.department());
            ps.setInt(5, student.graduationYear());
            ps.setBigDecimal(6, student.cgpa());
            ps.setInt(7, student.activeBacklogs());
            ps.executeUpdate();
            LOGGER.info("operation=add status=ok");
        } catch (SQLException ex) {
            throw translateException("add", ex);
        }
    }

    @Override
    public List<Student> findAll() {
        List<Student> students = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                students.add(mapRow(rs));
            }
            LOGGER.info(() -> "operation=findAll status=ok count=" + students.size());
            return students;
        } catch (SQLException ex) {
            throw translateException("findAll", ex);
        }
    }

    @Override
    public Optional<Student> findByRollNumber(String rollNumber) {
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_ROLL)) {

            ps.setString(1, rollNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    LOGGER.info("operation=findByRollNumber status=found");
                    return Optional.of(mapRow(rs));
                }
                LOGGER.info("operation=findByRollNumber status=not_found");
                return Optional.empty();
            }
        } catch (SQLException ex) {
            throw translateException("findByRollNumber", ex);
        }
    }

    @Override
    public boolean update(String rollNumber, Student updatedStudent) {
        Objects.requireNonNull(updatedStudent, "Updated student must not be null.");
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {

            ps.setString(1, updatedStudent.fullName());
            ps.setString(2, updatedStudent.email());
            ps.setString(3, updatedStudent.department());
            ps.setInt(4, updatedStudent.graduationYear());
            ps.setBigDecimal(5, updatedStudent.cgpa());
            ps.setInt(6, updatedStudent.activeBacklogs());
            ps.setString(7, rollNumber);

            boolean updated = ps.executeUpdate() > 0;
            LOGGER.info(() -> "operation=update status=" + (updated ? "ok" : "not_found"));
            return updated;
        } catch (SQLException ex) {
            throw translateException("update", ex);
        }
    }

    @Override
    public boolean deleteByRollNumber(String rollNumber) {
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {

            ps.setString(1, rollNumber);
            boolean deleted = ps.executeUpdate() > 0;
            LOGGER.info(() -> "operation=delete status=" + (deleted ? "ok" : "not_found"));
            return deleted;
        } catch (SQLException ex) {
            throw translateException("delete", ex);
        }
    }

    private static Student mapRow(ResultSet rs) throws SQLException {
        return new Student(
                rs.getString("roll_number"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("department"),
                rs.getInt("graduation_year"),
                rs.getBigDecimal("cgpa"),
                rs.getInt("active_backlogs")
        );
    }

    private RuntimeException translateException(String operation, SQLException ex) {
        int errorCode = ex.getErrorCode();
        String sqlState = ex.getSQLState() == null ? "UNKNOWN" : ex.getSQLState();

        // Log only sanitized diagnostics: no SQL statements, no PII, no credentials, no raw DB error text.
        LOGGER.log(Level.WARNING,
                "operation={0} status=error sqlState={1} errorCode={2}",
                new Object[]{operation, sqlState, errorCode});

        if (errorCode == MYSQL_DUPLICATE_KEY) {
            return new DuplicateRecordException(duplicateMessageFor(ex));
        }

        if (errorCode == MYSQL_CHECK_VIOLATION) {
            return new ValidationException("Student data violates database validation constraints.");
        }

        if (errorCode == MYSQL_DATA_TOO_LONG) {
            return new ValidationException("One or more fields exceed the maximum allowed length.");
        }

        if (isConnectionOrAuthError(ex, sqlState, errorCode)) {
            return new DataAccessException(
                    "Unable to connect to the database. Please verify service status and credentials."
            );
        }

        return new DataAccessException("A database error occurred while processing your request.");
    }

    private static String duplicateMessageFor(SQLException ex) {
        String rawMessage = ex.getMessage() == null ? "" : ex.getMessage().toLowerCase(Locale.ROOT);
        if (rawMessage.contains("uk_students_roll_number") || rawMessage.contains("roll_number")) {
            return "A student with that roll number already exists.";
        }
        if (rawMessage.contains("uk_students_email") || rawMessage.contains("email")) {
            return "A student with that email address already exists.";
        }
        return "A student with that roll number or email address already exists.";
    }

    private static boolean isConnectionOrAuthError(SQLException ex, String sqlState, int errorCode) {
        return ex instanceof SQLNonTransientConnectionException
                || ex instanceof SQLTransientConnectionException
                || sqlState.startsWith("08")
                || sqlState.startsWith("28")
                || errorCode == MYSQL_ACCESS_DENIED_DB
                || errorCode == MYSQL_ACCESS_DENIED_USER
                || errorCode == MYSQL_CONNECTION_LOCAL
                || errorCode == MYSQL_CONNECTION_HOST
                || errorCode == MYSQL_SERVER_GONE
                || errorCode == MYSQL_LOST_CONNECTION;
    }
}
