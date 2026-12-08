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
    void addStudent_startsIdAtOneSetsOwnerAndTrimsFields() {
        Student input = new Student(null, "  Vamsi  ", " Naik ", " vamsi@example.com ", " 9876543210 ", "  ", " CSE ", 22);
        when(studentRepository.existsByEmailIgnoreCaseAndOwnerUsernameIgnoreCase("vamsi@example.com", "vamsi")).thenReturn(false);
        when(studentRepository.findMaxId()).thenReturn(0L);
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        Student saved = studentService.addStudent(input, "vamsi");

        assertEquals(1L, saved.getId());
        assertEquals("vamsi", saved.getOwnerUsername());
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
        when(studentRepository.existsByEmailIgnoreCaseAndOwnerUsernameIgnoreCase("second@example.com", "vamsi")).thenReturn(false);
        when(studentRepository.findMaxId()).thenReturn(1L);
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        Student saved = studentService.addStudent(input, "vamsi");

        assertEquals(2L, saved.getId());
        assertEquals("vamsi", saved.getOwnerUsername());
    }

    @Test
    void addStudent_duplicateEmailInSameOwnerThrowsConflict() {
        Student input = new Student(null, "Vamsi", "Naik", "vamsi@example.com", null, null, null, 22);
        when(studentRepository.existsByEmailIgnoreCaseAndOwnerUsernameIgnoreCase("vamsi@example.com", "vamsi")).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> studentService.addStudent(input, "vamsi"));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(studentRepository, never()).save(any());
    }

    @Test
    void getStudentById_otherOwnerThrows404() {
        when(studentRepository.findByIdAndOwnerUsernameIgnoreCase(1L, "other")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> studentService.getStudentById(1L, "other"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void updateStudent_updatesFieldsAndSaves() {
        Student existing = new Student(1L, "Old", "Name", "old@example.com", "111", "Java", "CSE", 20);
        existing.setOwnerUsername("vamsi");
        Student update = new Student(null, " New ", " Student ", "new@example.com", "222", "Spring", "IT", 21);

        when(studentRepository.findByIdAndOwnerUsernameIgnoreCase(1L, "vamsi")).thenReturn(Optional.of(existing));
        when(studentRepository.existsByEmailIgnoreCaseAndOwnerUsernameIgnoreCaseAndIdNot("new@example.com", "vamsi", 1L))
                .thenReturn(false);
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        Student result = studentService.updateStudent(1L, update, "vamsi");

        assertEquals("New", result.getFirstName());
        assertEquals("Student", result.getLastName());
        assertEquals("new@example.com", result.getEmail());
        assertEquals("IT", result.getDepartment());
        assertEquals(21, result.getAge());
    }

    @Test
    void deleteStudent_userRoleThrowsForbidden() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> studentService.deleteStudent(1L, "vamsi", "USER"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(studentRepository, never()).delete(any());
    }

    @Test
    void deleteAllStudents_adminDeletesOnlyOwnRecords() {
        studentService.deleteAllStudents("vamsi", "ADMIN");
        verify(studentRepository, times(1)).deleteByOwnerUsernameIgnoreCase("vamsi");
    }

    @Test
    void getStudents_usesOwnerScopedSearchWhenProvided() {
        Student s = new Student(1L, "Vamsi", "Naik", "vamsi@example.com", null, null, "CSE", 22);
        Page<Student> page = new PageImpl<>(List.of(s));
        when(studentRepository.searchByOwner(eq("vamsi"), eq("vamsi"), any(Pageable.class))).thenReturn(page);

        Page<Student> result = studentService.getStudents(0, 5, " vamsi ", "vamsi");

        assertEquals(1, result.getTotalElements());
        verify(studentRepository, never()).findByOwnerUsernameIgnoreCase(any(), any());
    }

    @Test
    void getStudents_invalidPageThrowsBadRequest() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> studentService.getStudents(-1, 5, null, "vamsi"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }
}
