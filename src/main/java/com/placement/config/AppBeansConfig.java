package com.placement.config;

import com.placement.dao.JdbcStudentRepository;
import com.placement.dao.JdbcUserRepository;
import com.placement.dao.StudentRepository;
import com.placement.dao.UserRepository;
import com.placement.security.AppUserDetailsService;
import com.placement.service.AuthService;
import com.placement.service.EligibilityCriteria;
import com.placement.service.EligibilityService;
import com.placement.service.StudentService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Wires core domain services, JDBC repositories, and validated environment configs
 * into the Spring Boot application context.
 */
@Configuration
public class AppBeansConfig {

    @Bean
    public DatabaseConfig databaseConfig() {
        return DatabaseConfig.fromEnvironment();
    }

    @Bean
    public EligibilityCriteria initialEligibilityCriteria() {
        return EligibilityCriteria.fromEnvironment();
    }

    @Bean
    public StudentRepository studentRepository(DatabaseConfig databaseConfig) {
        return new JdbcStudentRepository(databaseConfig::openConnection);
    }

    @Bean
    public UserRepository userRepository(DatabaseConfig databaseConfig) {
        return new JdbcUserRepository(databaseConfig::openConnection);
    }

    @Bean
    public EligibilityService eligibilityService(EligibilityCriteria initialEligibilityCriteria) {
        return new EligibilityService(initialEligibilityCriteria);
    }

    @Bean
    public StudentService studentService(StudentRepository studentRepository, EligibilityService eligibilityService) {
        return new StudentService(studentRepository, eligibilityService);
    }

    @Bean
    public AuthService authService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return new AuthService(userRepository, passwordEncoder);
    }

    @Bean
    public UserDetailsService userDetailsService(UserRepository userRepository) {
        return new AppUserDetailsService(userRepository);
    }
}
