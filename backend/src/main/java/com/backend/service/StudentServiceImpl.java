package com.backend.service;

import com.backend.entity.Student;
import com.backend.repository.StudentRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class StudentServiceImpl implements StudentService {

    @Autowired
    private StudentRepository studentRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String trimOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private boolean isAdmin(String role) {
        return "ADMIN".equalsIgnoreCase(role);
    }

    private void normalizeAndValidate(Student student) {
        if (student == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Student data is required");
        }

        student.setFirstName(trimOrEmpty(student.getFirstName()));
        student.setLastName(trimOrEmpty(student.getLastName()));
        student.setEmail(trimOrEmpty(student.getEmail()));
        student.setPhone(trimOrNull(student.getPhone()));
        student.setCourse(trimOrNull(student.getCourse()));
        student.setDepartment(trimOrNull(student.getDepartment()));

        if (student.getFirstName().isEmpty() || student.getLastName().isEmpty() || student.getEmail().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "First name, last name, and email are required"
            );
        }
    }

    private void requireAdmin(String role) {
        if (!isAdmin(role)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only ADMIN role can delete student records"
            );
        }
    }

    @Override
    @Transactional
    public synchronized Student addStudent(Student student, String username) {
        normalizeAndValidate(student);

        if (studentRepository.existsByEmailIgnoreCaseAndOwnerUsernameIgnoreCase(student.getEmail(), username)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already exists in your records"
            );
        }

        Long maxId = studentRepository.findMaxId();
        long nextId = (maxId == null ? 0L : maxId) + 1L;
        student.setId(nextId);
        student.setOwnerUsername(username);

        return studentRepository.save(student);
    }

    @Override
    public Student getStudentById(Long id, String username, String role) {
        if (isAdmin(role)) {
            return studentRepository.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Student not found"
                    ));
        }

        return studentRepository.findByIdAndOwnerUsernameIgnoreCase(id, username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Student not found"
                ));
    }

    @Override
    public Student updateStudent(Long id, Student student, String username, String role) {
        Student existingStudent = getStudentById(id, username, role);
        normalizeAndValidate(student);

        String targetOwner = existingStudent.getOwnerUsername() != null
                ? existingStudent.getOwnerUsername()
                : username;

        if (studentRepository.existsByEmailIgnoreCaseAndOwnerUsernameIgnoreCaseAndIdNot(
                student.getEmail(), targetOwner, id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already exists in records"
            );
        }

        existingStudent.setFirstName(student.getFirstName());
        existingStudent.setLastName(student.getLastName());
        existingStudent.setEmail(student.getEmail());
        existingStudent.setPhone(student.getPhone());
        existingStudent.setCourse(student.getCourse());
        existingStudent.setDepartment(student.getDepartment());
        existingStudent.setAge(student.getAge());

        return studentRepository.save(existingStudent);
    }

    @Override
    @Transactional
    public void deleteStudent(Long id, String username, String role) {
        requireAdmin(role);
        Student student = getStudentById(id, username, role);
        studentRepository.delete(student);
    }

    @Override
    @Transactional
    public void deleteAllStudents(String username, String role) {
        requireAdmin(role);
        studentRepository.deleteAllInBatch();
        if (entityManager != null) {
            try {
                entityManager.createNativeQuery("ALTER TABLE students AUTO_INCREMENT = 1").executeUpdate();
            } catch (Exception ignored) {
                // Safe fallback if the underlying database does not support ALTER TABLE AUTO_INCREMENT
            }
        }
    }

    @Override
    public Page<Student> getStudents(
            int page,
            int size,
            String search,
            String username,
            String role) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid page or size"
            );
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by("id").descending()
        );

        String keyword = (search == null) ? "" : search.trim();

        // ADMIN views all students across all enrolled users; USER views only their own
        if (isAdmin(role)) {
            if (keyword.isEmpty()) {
                return studentRepository.findAll(pageable);
            }
            return studentRepository.searchAll(keyword, pageable);
        }

        if (keyword.isEmpty()) {
            return studentRepository.findByOwnerUsernameIgnoreCase(username, pageable);
        }
        return studentRepository.searchByOwner(username, keyword, pageable);
    }
}
