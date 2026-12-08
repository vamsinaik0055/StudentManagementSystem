package com.backend;

import com.backend.controller.HealthController;
import com.backend.controller.StudentController;
import com.backend.entity.Student;
import com.backend.exception.GlobalExceptionHandler;
import com.backend.security.AuthInterceptor;
import com.backend.service.StudentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class StudentControllerTest {

    private MockMvc mockMvc;

    @Mock
    private StudentService studentService;

    @InjectMocks
    private StudentController studentController;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(studentController, new HealthController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void healthEndpointReturnsUp() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void getStudentsRequiresAuthenticatedAttribute() throws Exception {
        mockMvc.perform(get("/api/students"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getStudentsReturnsPageForAuthenticatedUser() throws Exception {
        Student student = new Student(1L, "Vamsi", "Naik", "vamsi@example.com", "9876543210", "Java", "CSE", 22);
        when(studentService.getStudents(0, 5, null, "vamsi", "ADMIN"))
                .thenReturn(new PageImpl<>(List.of(student), PageRequest.of(0, 5), 1));

        mockMvc.perform(get("/api/students")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, "vamsi")
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].firstName").value("Vamsi"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void addStudentValidatesRequiredFields() throws Exception {
        String invalidJson = "{\"firstName\":\"\",\"lastName\":\"Naik\",\"email\":\"bad-email\"}";

        mockMvc.perform(post("/api/students")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, "vamsi")
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void addStudentRejectsInvalidPhoneNumber() throws Exception {
        String invalidPhoneJson = "{\"firstName\":\"Vamsi\",\"lastName\":\"Naik\",\"email\":\"vamsi@example.com\",\"phone\":\"12345678901\"}";

        mockMvc.perform(post("/api/students")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, "vamsi")
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPhoneJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Phone number must contain 1 to 10 digits only"));
    }

    @Test
    void addStudentReturnsCreatedStudent() throws Exception {
        Student saved = new Student(1L, "Vamsi", "Naik", "vamsi@example.com", "9876543210", "Java", "CSE", 22);
        when(studentService.addStudent(any(Student.class), eq("vamsi"))).thenReturn(saved);

        String validJson = "{\"firstName\":\"Vamsi\",\"lastName\":\"Naik\",\"email\":\"vamsi@example.com\",\"phone\":\"9876543210\",\"course\":\"Java\",\"department\":\"CSE\",\"age\":22}";

        mockMvc.perform(post("/api/students")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, "vamsi")
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("vamsi@example.com"));
    }

    @Test
    void updateStudentReturnsUpdatedStudent() throws Exception {
        Student updated = new Student(1L, "Vamsi", "Updated", "vamsi@example.com", "9876543210", "React", "IT", 23);
        when(studentService.updateStudent(eq(1L), any(Student.class), eq("vamsi"), eq("ADMIN"))).thenReturn(updated);

        String validJson = "{\"firstName\":\"Vamsi\",\"lastName\":\"Updated\",\"email\":\"vamsi@example.com\",\"phone\":\"9876543210\",\"course\":\"React\",\"department\":\"IT\",\"age\":23}";

        mockMvc.perform(put("/api/students/1")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, "vamsi")
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("Updated"));
    }

    @Test
    void deleteStudentReturnsSuccessMessage() throws Exception {
        mockMvc.perform(delete("/api/students/1")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, "vamsi")
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(content().string("Student deleted successfully"));
    }

    @Test
    void deleteAllStudentsReturnsSuccessMessage() throws Exception {
        mockMvc.perform(delete("/api/students")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, "vamsi")
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(content().string("All students deleted successfully"));
    }
}
