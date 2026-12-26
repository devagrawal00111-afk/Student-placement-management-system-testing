package com.placement.dao;

import com.placement.model.Student;

import java.util.List;
import java.util.Optional;

public interface StudentRepository {

    void add(Student student);

    List<Student> findAll();

    Optional<Student> findByRollNumber(String rollNumber);

    boolean update(String rollNumber, Student updatedStudent);

    boolean deleteByRollNumber(String rollNumber);
}
