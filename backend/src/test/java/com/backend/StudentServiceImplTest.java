package com.backend;

import com.backend.entity.Student;
import com.backend.repository.StudentRepository;
import com.backend.service.StudentServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudentServiceImplTest {

    @Mock
    private StudentRepository studentRepository;

    @InjectMocks
    private StudentServiceImpl studentService;

    @Test
    void addStudent_startsIdAtOneWhenTableIsEmptyAndTrimsFields() {
        Student input = new Student(null, "  Vamsi  ", " Naik ", " vamsi@example.com ", " 9876543210 ", "  ", " CSE ", 22);
        when(studentRepository.existsByEmailIgnoreCase("vamsi@example.com")).thenReturn(false);
        when(studentRepository.findMaxId()).thenReturn(0L);
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        Student saved = studentService.addStudent(input);

        assertEquals(1L, saved.getId());
        assertEquals("Vamsi", saved.getFirstName());
        assertEquals("Naik", saved.getLastName());
        assertEquals("vamsi@example.com", saved.getEmail());
        assertEquals("9876543210", saved.getPhone());
        assertNull(saved.getCourse());
        assertEquals("CSE", saved.getDepartment());
        assertEquals(22, saved.getAge());
    }

    @Test
    void addStudent_incrementsMaxIdSequentially() {
        Student input = new Student(null, "Second", "User", "second@example.com", null, null, null, 20);
        when(studentRepository.existsByEmailIgnoreCase("second@example.com")).thenReturn(false);
        when(studentRepository.findMaxId()).thenReturn(1L);
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        Student saved = studentService.addStudent(input);

        assertEquals(2L, saved.getId());
    }

    @Test
    void addStudent_duplicateEmailThrowsConflict() {
        Student input = new Student(null, "Vamsi", "Naik", "vamsi@example.com", null, null, null, 22);
        when(studentRepository.existsByEmailIgnoreCase("vamsi@example.com")).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> studentService.addStudent(input));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(studentRepository, never()).save(any());
    }

    @Test
    void getStudentById_notFoundThrows404() {
        when(studentRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> studentService.getStudentById(99L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void updateStudent_updatesFieldsAndSaves() {
        Student existing = new Student(1L, "Old", "Name", "old@example.com", "111", "Java", "CSE", 20);
        Student update = new Student(null, " New ", " Student ", "new@example.com", "222", "Spring", "IT", 21);

        when(studentRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(studentRepository.existsByEmailIgnoreCaseAndIdNot("new@example.com", 1L)).thenReturn(false);
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        Student result = studentService.updateStudent(1L, update);

        assertEquals("New", result.getFirstName());
        assertEquals("Student", result.getLastName());
        assertEquals("new@example.com", result.getEmail());
        assertEquals("IT", result.getDepartment());
        assertEquals(21, result.getAge());
    }

    @Test
    void deleteAllStudents_deletesAllInBatch() {
        studentService.deleteAllStudents();
        verify(studentRepository, times(1)).deleteAllInBatch();
    }

    @Test
    void getStudents_usesSearchWhenProvided() {
        Student s = new Student(1L, "Vamsi", "Naik", "vamsi@example.com", null, null, "CSE", 22);
        Page<Student> page = new PageImpl<>(List.of(s));
        when(studentRepository.findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
                eq("vamsi"), eq("vamsi"), eq("vamsi"), any(Pageable.class))).thenReturn(page);

        Page<Student> result = studentService.getStudents(0, 5, " vamsi ");

        assertEquals(1, result.getTotalElements());
        verify(studentRepository, never()).findAll(any(Pageable.class));
    }

    @Test
    void getStudents_invalidPageThrowsBadRequest() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> studentService.getStudents(-1, 5, null));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }
}
