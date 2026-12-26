package com.placement;

import com.placement.config.DatabaseConfig;
import com.placement.dao.JdbcStudentRepository;
import com.placement.dao.StudentRepository;
import com.placement.exception.AppException;
import com.placement.logging.LogConfig;
import com.placement.service.EligibilityCriteria;
import com.placement.service.EligibilityService;
import com.placement.service.StudentService;
import com.placement.ui.ConsoleMenu;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Scanner;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Application entry point for the Student Placement Management System.
 * Starts the Spring Boot web UI by default; pass {@code --cli} to launch the interactive console menu.
 */
@SpringBootApplication
public class Main {

    private static final Logger LOGGER = Logger.getLogger(Main.class.getName());

    public static void main(String[] args) {
        LogConfig.configure(System::getenv);

        boolean cliMode = Arrays.asList(args).contains("--cli");
        if (cliMode) {
            runCli();
            return;
        }

        try {
            // Validate required configuration eagerly before starting the web server.
            DatabaseConfig.fromEnvironment();
            EligibilityCriteria.fromEnvironment();
            com.placement.security.RateLimitConfig.fromEnvironment();
            SpringApplication.run(Main.class, args);
        } catch (AppException ex) {
            System.err.println("Configuration error: " + ex.getMessage());
            System.exit(1);
        } catch (RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Fatal web startup error", ex);
            System.err.println("Error: Application failed to start due to an unexpected error.");
            System.exit(1);
        }
    }

    private static void runCli() {
        try {
            DatabaseConfig databaseConfig = DatabaseConfig.fromEnvironment();
            EligibilityCriteria criteria = EligibilityCriteria.fromEnvironment();

            StudentRepository repository = new JdbcStudentRepository(databaseConfig::openConnection);
            EligibilityService eligibilityService = new EligibilityService(criteria);
            StudentService studentService = new StudentService(repository, eligibilityService);

            try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
                ConsoleMenu menu = new ConsoleMenu(studentService, scanner, System.out);
                menu.run();
            }
        } catch (AppException ex) {
            System.err.println("Configuration error: " + ex.getMessage());
            System.exit(1);
        } catch (RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Fatal CLI startup error", ex);
            System.err.println("Error: Application failed to start due to an unexpected error.");
            System.exit(1);
        }
    }
}
