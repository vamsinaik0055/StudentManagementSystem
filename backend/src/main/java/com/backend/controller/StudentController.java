package com.backend.controller;

import com.backend.entity.Student;
import com.backend.security.AuthInterceptor;
import com.backend.service.StudentService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/students")
@CrossOrigin(
    origins = "*",
    allowedHeaders = "*",
    methods = {
        RequestMethod.GET,
        RequestMethod.POST,
        RequestMethod.PUT,
        RequestMethod.DELETE,
        RequestMethod.OPTIONS
    }
)
public class StudentController {

    @Autowired
    private StudentService studentService;

    private String requireUsername(HttpServletRequest request) {
        Object username = request.getAttribute(AuthInterceptor.ATTR_USERNAME);
        if (username == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return username.toString();
    }

    private String requireRole(HttpServletRequest request) {
        Object role = request.getAttribute(AuthInterceptor.ATTR_ROLE);
        return role != null ? role.toString() : "USER";
    }

    // Add student
    @PostMapping
    public Student addStudent(@Valid @RequestBody Student student, HttpServletRequest request) {
        return studentService.addStudent(student, requireUsername(request));
    }

    // Get students (all students for ADMIN; own students for USER)
    @GetMapping
    public Page<Student> getStudents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(required = false) String search,
            HttpServletRequest request) {

        return studentService.getStudents(
                page, size, search, requireUsername(request), requireRole(request));
    }

    // Get student by ID
    @GetMapping("/{id}")
    public Student getStudentById(@PathVariable Long id, HttpServletRequest request) {
        return studentService.getStudentById(id, requireUsername(request), requireRole(request));
    }

    // Update student
    @PutMapping("/{id}")
    public Student updateStudent(
            @PathVariable Long id,
            @Valid @RequestBody Student student,
            HttpServletRequest request) {

        return studentService.updateStudent(
                id, student, requireUsername(request), requireRole(request));
    }

    // Delete student
    @DeleteMapping("/{id}")
    public String deleteStudent(@PathVariable Long id, HttpServletRequest request) {
        studentService.deleteStudent(id, requireUsername(request), requireRole(request));
        return "Student deleted successfully";
    }

    // Delete all students (ADMIN only)
    @DeleteMapping
    public String deleteAllStudents(HttpServletRequest request) {
        studentService.deleteAllStudents(requireUsername(request), requireRole(request));
        return "All students deleted successfully";
    }
}
