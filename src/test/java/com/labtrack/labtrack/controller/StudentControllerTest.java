package com.labtrack.labtrack.controller;

import com.labtrack.labtrack.dto.ActiveLoanDTO;
import com.labtrack.labtrack.dto.ActiveLoanItemDTO;
import com.labtrack.labtrack.dto.StudentLoanHistoryDTO;
import com.labtrack.labtrack.dto.StudentResponse;
import com.labtrack.labtrack.dto.StudentSummaryDTO;
import com.labtrack.labtrack.exception.StudentNotFoundException;
import com.labtrack.labtrack.service.StudentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentControllerTest {

    @Mock
    private StudentService studentService;

    @InjectMocks
    private StudentController studentController;

    @Test
    void shouldReturn200WithPage_WhenListingStudents() {
        // Arrange
        StudentSummaryDTO summary = StudentSummaryDTO.builder()
                .id(1L)
                .name("João Silva")
                .registrationNumber("2021001")
                .professorName("Marcos Andrade")
                .overdue(false)
                .build();
        Page<StudentSummaryDTO> page = new PageImpl<>(List.of(summary));

        when(studentService.findAll(eq("joão"), any(PageRequest.class))).thenReturn(page);

        // Act
        ResponseEntity<Page<StudentSummaryDTO>> response =
                studentController.listStudents("joão", 0, 10);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getContent()).hasSize(1);
        assertThat(response.getBody().getContent().get(0).getRegistrationNumber()).isEqualTo("2021001");
    }

    @Test
    void shouldReturn200WithPage_WhenGettingLoanHistory() {
        // Arrange
        String registration = "2021001";
        StudentLoanHistoryDTO event = StudentLoanHistoryDTO.builder()
                .loanId(1L)
                .eventType("RETIRADA")
                .eventDate(LocalDateTime.now())
                .equipmentId(1L)
                .equipmentName("Multímetro Digital")
                .professorName("Prof. Marcos Andrade")
                .quantity(1)
                .build();
        Page<StudentLoanHistoryDTO> page = new PageImpl<>(List.of(event));

        when(studentService.findLoanHistoryByRegistration(eq(registration), any(PageRequest.class)))
                .thenReturn(page);

        // Act
        ResponseEntity<Page<StudentLoanHistoryDTO>> response =
                studentController.getLoanHistory(registration, 0, 10);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getContent()).hasSize(1);
        assertThat(response.getBody().getContent().get(0).getEventType()).isEqualTo("RETIRADA");
    }

    @Test
    void shouldThrowStudentNotFoundException_WhenGetLoanHistoryFindsNoStudent() {
        // Arrange
        String registration = "9999999";
        when(studentService.findLoanHistoryByRegistration(eq(registration), any(PageRequest.class)))
                .thenThrow(new StudentNotFoundException(registration));

        // Act & Assert
        assertThatThrownBy(() -> studentController.getLoanHistory(registration, 0, 10))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining(registration);
    }

    @Test
    void shouldReturn200_WhenStudentHasActiveLoans() {
        // Arrange
        String registration = "2021001";
        ActiveLoanDTO loanDTO = ActiveLoanDTO.builder()
                .loanId(1L)
                .checkoutDate(LocalDateTime.now())
                .expectedReturnDate(LocalDateTime.now().plusDays(7))
                .loanStatus("in_progress")
                .items(List.of(
                        ActiveLoanItemDTO.builder()
                                .loanItemId(1L)
                                .equipmentId(1L)
                                .equipmentName("Multímetro Digital")
                                .checkoutPhoto("checkout.jpg")
                                .checkoutCondition("GOOD")
                                .itemStatus("loaned")
                                .build()
                ))
                .build();

        when(studentService.findActiveLoansByRegistration(registration))
                .thenReturn(List.of(loanDTO));

        // Act
        ResponseEntity<List<ActiveLoanDTO>> response = studentController
                .getActiveLoans(registration);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).hasSize(1);
        assertThat(response.getBody().get(0).getLoanId()).isEqualTo(1L);
        assertThat(response.getBody().get(0).getLoanStatus()).isEqualTo("in_progress");
    }

    @Test
    void shouldReturn200WithEmptyList_WhenStudentHasNoActiveLoans() {
        // Arrange
        String registration = "2021001";
        when(studentService.findActiveLoansByRegistration(registration))
                .thenReturn(List.of());

        // Act
        ResponseEntity<List<ActiveLoanDTO>> response = studentController
                .getActiveLoans(registration);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).isEmpty();
    }

    @Test
    void shouldReturn200_WhenStudentFoundByRegistration() {
        // Arrange
        String registration = "2021001";
        StudentResponse response = new StudentResponse(
                1L, "João Silva", registration, "joao@email.com", "1199999999",
                java.math.BigDecimal.valueOf(100), LocalDateTime.now());

        when(studentService.findByRegistrationNumber(registration)).thenReturn(response);

        // Act
        ResponseEntity<StudentResponse> result = studentController.getByRegistration(registration);

        // Assert
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).isNotNull();
        assertThat(result.getBody().registrationNumber()).isEqualTo(registration);
        assertThat(result.getBody().name()).isEqualTo("João Silva");
    }

    @Test
    void shouldThrowStudentNotFoundException_WhenGetByRegistrationFindsNoStudent() {
        // Arrange
        String registration = "9999999";
        when(studentService.findByRegistrationNumber(registration))
                .thenThrow(new StudentNotFoundException(registration));

        // Act & Assert
        assertThatThrownBy(() -> studentController.getByRegistration(registration))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining(registration);
    }

    @Test
    void shouldThrowStudentNotFoundException_WhenStudentNotFound() {
        // Arrange
        String registration = "9999999";
        when(studentService.findActiveLoansByRegistration(registration))
                .thenThrow(new StudentNotFoundException(registration));

        // Act & Assert
        // The controller no longer catches this locally - GlobalExceptionHandler
        // maps it to 404 at the HTTP layer (covered by an *IT test).
        assertThatThrownBy(() -> studentController.getActiveLoans(registration))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining("Aluno não encontrado com matrícula: " + registration);
    }
}
