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
    void getStudents_adminSeesAllStudentsAcrossUsers() {
        Student s1 = new Student(1L, "Vamsi", "Naik", "vamsi@example.com", null, null, "CSE", 22);
        s1.setOwnerUsername("user1");
        Student s2 = new Student(2L, "Ravi", "Kumar", "ravi@example.com", null, null, "ECE", 21);
        s2.setOwnerUsername("user2");
        when(studentRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(s2, s1)));

        Page<Student> result = studentService.getStudents(0, 5, null, "admin1", "ADMIN");

        assertEquals(2, result.getTotalElements());
        verify(studentRepository, times(1)).findAll(any(Pageable.class));
        verify(studentRepository, never()).findByOwnerUsernameIgnoreCase(any(), any());
    }

    @Test
    void getStudents_userSeesOnlyOwnStudents() {
        Student s1 = new Student(1L, "Vamsi", "Naik", "vamsi@example.com", null, null, "CSE", 22);
        when(studentRepository.findByOwnerUsernameIgnoreCase(eq("user1"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(s1)));

        Page<Student> result = studentService.getStudents(0, 5, null, "user1", "USER");

        assertEquals(1, result.getTotalElements());
        verify(studentRepository, never()).findAll(any(Pageable.class));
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
    void getStudentById_otherUserThrows404ForUserRoleButAdminCanAccess() {
        Student s = new Student(1L, "Vamsi", "Naik", "vamsi@example.com", null, null, "CSE", 22);
        s.setOwnerUsername("user1");

        when(studentRepository.findByIdAndOwnerUsernameIgnoreCase(1L, "other")).thenReturn(Optional.empty());
        when(studentRepository.findById(1L)).thenReturn(Optional.of(s));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> studentService.getStudentById(1L, "other", "USER"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());

        Student foundByAdmin = studentService.getStudentById(1L, "admin1", "ADMIN");
        assertEquals("Vamsi", foundByAdmin.getFirstName());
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

        Student result = studentService.updateStudent(1L, update, "vamsi", "USER");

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
    void deleteAllStudents_adminDeletesAllInBatch() {
        studentService.deleteAllStudents("admin1", "ADMIN");
        verify(studentRepository, times(1)).deleteAllInBatch();
    }

    @Test
    void getStudents_usesOwnerScopedSearchForUser() {
        Student s = new Student(1L, "Vamsi", "Naik", "vamsi@example.com", null, null, "CSE", 22);
        Page<Student> page = new PageImpl<>(List.of(s));
        when(studentRepository.searchByOwner(eq("vamsi"), eq("vamsi"), any(Pageable.class))).thenReturn(page);

        Page<Student> result = studentService.getStudents(0, 5, " vamsi ", "vamsi", "USER");

        assertEquals(1, result.getTotalElements());
        verify(studentRepository, never()).findByOwnerUsernameIgnoreCase(any(), any());
    }

    @Test
    void getStudents_invalidPageThrowsBadRequest() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> studentService.getStudents(-1, 5, null, "vamsi", "USER"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }
}
