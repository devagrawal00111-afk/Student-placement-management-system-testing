package com.placement.config;

import com.placement.exception.ConfigurationException;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseConfigTest {

    @Test
    void acceptsValidEnvironmentSettingsAndRedactsToString() {
        Map<String, String> env = Map.of(
                DatabaseConfig.ENV_DB_URL, "jdbc:mysql://localhost:3306/student_placement?sslMode=REQUIRED",
                DatabaseConfig.ENV_DB_USER, "spms_app",
                DatabaseConfig.ENV_DB_PASSWORD, "SuperSecretValue!"
        );

        DatabaseConfig config = DatabaseConfig.fromLookup(env::get);
        String rendered = config.toString();
        assertFalse(rendered.contains("SuperSecretValue!"));
        assertFalse(rendered.contains("spms_app"));
        assertFalse(rendered.contains("localhost"));
    }

    @Test
    void rejectsMissingRequiredVariables() {
        ConfigurationException ex = assertThrows(
                ConfigurationException.class,
                () -> DatabaseConfig.fromLookup(key -> null)
        );
        assertTrue(ex.getMessage().contains(DatabaseConfig.ENV_DB_URL));
    }

    @Test
    void rejectsNonMysqlUrlAndEmbeddedCredentials() {
        Map<String, String> badScheme = Map.of(
                DatabaseConfig.ENV_DB_URL, "jdbc:postgresql://localhost:5432/db",
                DatabaseConfig.ENV_DB_USER, "spms_app",
                DatabaseConfig.ENV_DB_PASSWORD, "secret"
        );
        assertThrows(ConfigurationException.class, () -> DatabaseConfig.fromLookup(badScheme::get));

        Map<String, String> embeddedPassword = Map.of(
                DatabaseConfig.ENV_DB_URL, "jdbc:mysql://localhost:3306/db?password=leak",
                DatabaseConfig.ENV_DB_USER, "spms_app",
                DatabaseConfig.ENV_DB_PASSWORD, "secret"
        );
        ConfigurationException ex = assertThrows(
                ConfigurationException.class,
                () -> DatabaseConfig.fromLookup(embeddedPassword::get)
        );
        assertFalse(ex.getMessage().contains("leak"));
    }
}
