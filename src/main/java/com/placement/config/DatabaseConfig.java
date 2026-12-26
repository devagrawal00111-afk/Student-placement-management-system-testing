package com.placement.config;

import com.placement.exception.ConfigurationException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Properties;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Loads and validates MySQL JDBC connection settings from environment variables.
 * Never exposes credentials or connection strings in exception messages or toString().
 */
public final class DatabaseConfig {

    public static final String ENV_DB_URL = "SPMS_DB_URL";
    public static final String ENV_DB_USER = "SPMS_DB_USER";
    public static final String ENV_DB_PASSWORD = "SPMS_DB_PASSWORD";

    private static final String REQUIRED_JDBC_PREFIX = "jdbc:mysql://";
    private static final Pattern EMBEDDED_CREDENTIAL_PARAM = Pattern.compile("(?i)(^|[?&;])(user|username|password)=");
    private static final String CONNECT_TIMEOUT_MS = "5000";
    private static final String SOCKET_TIMEOUT_MS = "15000";

    private final String jdbcUrl;
    private final String username;
    private final char[] password;

    private DatabaseConfig(String jdbcUrl, String username, char[] password) {
        this.jdbcUrl = jdbcUrl;
        this.username = username;
        this.password = password.clone();
    }

    public static DatabaseConfig fromEnvironment() {
        return fromLookup(System::getenv);
    }

    public static DatabaseConfig fromLookup(Function<String, String> env) {
        String url = requireNonBlank(env.apply(ENV_DB_URL), ENV_DB_URL);
        String user = requireNonBlank(env.apply(ENV_DB_USER), ENV_DB_USER);
        String pass = requireNonBlank(env.apply(ENV_DB_PASSWORD), ENV_DB_PASSWORD);

        if (!url.toLowerCase(Locale.ROOT).startsWith(REQUIRED_JDBC_PREFIX)) {
            throw new ConfigurationException(
                    "Invalid " + ENV_DB_URL + ": expected a MySQL JDBC URL starting with jdbc:mysql://."
            );
        }
        if (EMBEDDED_CREDENTIAL_PARAM.matcher(url).find()) {
            throw new ConfigurationException(
                    "Invalid " + ENV_DB_URL + ": do not embed credentials in the URL. "
                            + "Provide them via " + ENV_DB_USER + " and " + ENV_DB_PASSWORD + "."
            );
        }

        return new DatabaseConfig(url, user, pass.toCharArray());
    }

    public Connection openConnection() throws SQLException {
        Properties props = new Properties();
        props.setProperty("user", username);
        props.setProperty("password", new String(password));
        props.setProperty("connectTimeout", CONNECT_TIMEOUT_MS);
        props.setProperty("socketTimeout", SOCKET_TIMEOUT_MS);
        props.setProperty("useUnicode", "true");
        props.setProperty("characterEncoding", "UTF-8");
        return DriverManager.getConnection(jdbcUrl, props);
    }

    private static String requireNonBlank(String value, String envName) {
        if (value == null || value.isBlank()) {
            throw new ConfigurationException(
                    "Missing required environment variable: " + envName + "."
            );
        }
        return value.trim();
    }

    @Override
    public String toString() {
        return "DatabaseConfig[redacted]";
    }
}
