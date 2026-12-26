package com.placement.dao;

import com.placement.exception.DataAccessException;
import com.placement.exception.DuplicateRecordException;
import com.placement.exception.ValidationException;
import com.placement.model.AppUser;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLNonTransientConnectionException;
import java.sql.SQLTransientConnectionException;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of {@link UserRepository} using PreparedStatements and try-with-resources.
 */
public final class JdbcUserRepository implements UserRepository {

    private static final Logger LOGGER = Logger.getLogger(JdbcUserRepository.class.getName());

    private static final int MYSQL_DUPLICATE_KEY = 1062;
    private static final int MYSQL_DATA_TOO_LONG = 1406;
    private static final int MYSQL_CHECK_VIOLATION = 3819;
    private static final int MYSQL_ACCESS_DENIED_DB = 1044;
    private static final int MYSQL_ACCESS_DENIED_USER = 1045;
    private static final int MYSQL_CONNECTION_LOCAL = 2002;
    private static final int MYSQL_CONNECTION_HOST = 2003;
    private static final int MYSQL_SERVER_GONE = 2006;
    private static final int MYSQL_LOST_CONNECTION = 2013;

    private static final String SQL_INSERT_USER = """
            INSERT INTO users (full_name, email, password_hash, role)
            VALUES (?, ?, ?, ?)
            """;

    private static final String SQL_SELECT_BY_EMAIL = """
            SELECT id, full_name, email, password_hash, role
            FROM users
            WHERE email = ?
            """;

    private final ConnectionProvider connectionProvider;

    public JdbcUserRepository(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "Connection provider must not be null.");
    }

    @Override
    public void create(String fullName, String email, String passwordHash, String role) {
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT_USER)) {

            ps.setString(1, fullName);
            ps.setString(2, email);
            ps.setString(3, passwordHash);
            ps.setString(4, role);
            ps.executeUpdate();
            LOGGER.info("operation=createUser status=ok");
        } catch (SQLException ex) {
            throw translateException("createUser", ex);
        }
    }

    @Override
    public Optional<AppUser> findByEmail(String email) {
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_EMAIL)) {

            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    LOGGER.info("operation=findUserByEmail status=found");
                    return Optional.of(new AppUser(
                            rs.getLong("id"),
                            rs.getString("full_name"),
                            rs.getString("email"),
                            rs.getString("password_hash"),
                            rs.getString("role")
                    ));
                }
                LOGGER.info("operation=findUserByEmail status=not_found");
                return Optional.empty();
            }
        } catch (SQLException ex) {
            throw translateException("findUserByEmail", ex);
        }
    }

    private RuntimeException translateException(String operation, SQLException ex) {
        int errorCode = ex.getErrorCode();
        String sqlState = ex.getSQLState() == null ? "UNKNOWN" : ex.getSQLState();

        LOGGER.log(Level.WARNING,
                "operation={0} status=error sqlState={1} errorCode={2}",
                new Object[]{operation, sqlState, errorCode});

        if (errorCode == MYSQL_DUPLICATE_KEY) {
            return new DuplicateRecordException("Account registration could not be completed as a new record.");
        }
        if (errorCode == MYSQL_CHECK_VIOLATION) {
            return new ValidationException("Account details violate validation rules.");
        }
        if (errorCode == MYSQL_DATA_TOO_LONG) {
            return new ValidationException("One or more fields exceed the maximum allowed length.");
        }
        if (ex instanceof SQLNonTransientConnectionException
                || ex instanceof SQLTransientConnectionException
                || sqlState.startsWith("08")
                || sqlState.startsWith("28")
                || errorCode == MYSQL_ACCESS_DENIED_DB
                || errorCode == MYSQL_ACCESS_DENIED_USER
                || errorCode == MYSQL_CONNECTION_LOCAL
                || errorCode == MYSQL_CONNECTION_HOST
                || errorCode == MYSQL_SERVER_GONE
                || errorCode == MYSQL_LOST_CONNECTION) {
            return new DataAccessException(
                    "Unable to connect to the database. Please try again later."
            );
        }
        return new DataAccessException("A database error occurred while processing your request.");
    }
}
