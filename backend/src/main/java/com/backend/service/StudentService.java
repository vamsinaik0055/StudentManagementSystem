package com.backend.service;

import com.backend.entity.Student;
import org.springframework.data.domain.Page;

public interface StudentService {

    Student addStudent(Student student, String username);

    Student getStudentById(Long id, String username, String role);

    Student updateStudent(Long id, Student student, String username, String role);

    void deleteStudent(Long id, String username, String role);

    void deleteAllStudents(String username, String role);

    Page<Student> getStudents(
            int page,
            int size,
            String search,
            String username,
            String role
    );
}
