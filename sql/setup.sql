-- Student Placement Management System - Database Schema Setup (MySQL 8.0+)
-- Run this script with a MySQL administrative account during initial setup.
-- Do NOT configure the application to connect as root; see create_app_user.sql.example.

CREATE DATABASE IF NOT EXISTS student_placement
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE student_placement;

CREATE TABLE IF NOT EXISTS students (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    roll_number VARCHAR(32) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(254) NOT NULL,
    department VARCHAR(80) NOT NULL,
    graduation_year SMALLINT UNSIGNED NOT NULL,
    cgpa DECIMAL(4,2) NOT NULL,
    active_backlogs INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    CONSTRAINT uk_students_roll_number UNIQUE (roll_number),
    CONSTRAINT uk_students_email UNIQUE (email),

    CONSTRAINT chk_students_roll_number_nonblank CHECK (CHAR_LENGTH(TRIM(roll_number)) >= 2),
    CONSTRAINT chk_students_full_name_nonblank CHECK (CHAR_LENGTH(TRIM(full_name)) >= 2),
    CONSTRAINT chk_students_email_format CHECK (CHAR_LENGTH(TRIM(email)) >= 5 AND email LIKE '%_@_%._%'),
    CONSTRAINT chk_students_department_nonblank CHECK (CHAR_LENGTH(TRIM(department)) >= 2),
    CONSTRAINT chk_students_graduation_year CHECK (graduation_year BETWEEN 1950 AND 2100),
    CONSTRAINT chk_students_cgpa CHECK (cgpa >= 0.00 AND cgpa <= 10.00),
    CONSTRAINT chk_students_active_backlogs CHECK (active_backlogs >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT chk_users_full_name_nonblank CHECK (CHAR_LENGTH(TRIM(full_name)) >= 2),
    CONSTRAINT chk_users_email_format CHECK (CHAR_LENGTH(TRIM(email)) >= 5 AND email LIKE '%_@_%._%'),
    CONSTRAINT chk_users_role CHECK (role IN ('USER', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
