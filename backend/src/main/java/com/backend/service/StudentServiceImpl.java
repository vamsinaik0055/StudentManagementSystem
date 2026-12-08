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

    @Override
    @Transactional
    public synchronized Student addStudent(Student student) {
        normalizeAndValidate(student);

        if (studentRepository.existsByEmailIgnoreCase(student.getEmail())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already exists"
            );
        }

        Long maxId = studentRepository.findMaxId();
        long nextId = (maxId == null ? 0L : maxId) + 1L;
        student.setId(nextId);

        return studentRepository.save(student);
    }

    @Override
    public Student getStudentById(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Student not found"
                ));
    }

    @Override
    public Student updateStudent(Long id, Student student) {
        Student existingStudent = getStudentById(id);
        normalizeAndValidate(student);

        if (studentRepository.existsByEmailIgnoreCaseAndIdNot(student.getEmail(), id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already exists"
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
    public void deleteStudent(Long id) {
        Student student = getStudentById(id);
        studentRepository.delete(student);
    }

    @Override
    @Transactional
    public void deleteAllStudents() {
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
            String search) {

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

        if (search == null || search.trim().isEmpty()) {
            return studentRepository.findAll(pageable);
        }

        String keyword = search.trim();

        return studentRepository
                .findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
                        keyword, keyword, keyword, pageable
                );
    }
}
