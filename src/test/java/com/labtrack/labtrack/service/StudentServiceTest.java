package com.labtrack.labtrack.service;

import com.labtrack.labtrack.dto.ActiveLoanDTO;
import com.labtrack.labtrack.dto.ActiveLoanItemDTO;
import com.labtrack.labtrack.dto.StudentCreateRequest;
import com.labtrack.labtrack.dto.StudentLoanHistoryDTO;
import com.labtrack.labtrack.dto.StudentResponse;
import com.labtrack.labtrack.exception.DuplicateRegistrationNumberException;
import com.labtrack.labtrack.exception.StudentNotFoundException;
import com.labtrack.labtrack.model.*;
import com.labtrack.labtrack.repository.LoanItemRepository;
import com.labtrack.labtrack.repository.LoanRepository;
import com.labtrack.labtrack.repository.LoanReturnRepository;
import com.labtrack.labtrack.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.labtrack.labtrack.dto.StudentSummaryDTO;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private LoanItemRepository loanItemRepository;

    @Mock
    private LoanReturnRepository loanReturnRepository;

    @InjectMocks
    private StudentService studentService;

    private Student student;
    private Loan loan;
    private LoanItem loanItem;
    private Equipment equipment;
    private Professor professor;
    private String registration;

    @BeforeEach
    void setUp() {
        registration = "2021001";

        student = new Student();
        student.setId(1L);
        student.setRegistrationNumber(registration);
        student.setName("João Silva");
        student.setEmail("joao@email.com");
        student.setPhone("1199999999");
        student.setReliabilityRate(new BigDecimal("100.00"));
        student.setRegistrationDate(LocalDateTime.now());

        equipment = new Equipment();
        equipment.setId(1L);
        equipment.setName("Multímetro Digital");
        equipment.setIdentificationPhoto("multimetro.jpg");
        equipment.setCurrentStatus(EquipmentStatus.DISPONIVEL);

        professor = new Professor();
        professor.setId(1L);
        professor.setName("Marcos Andrade");
        professor.setEmail("marcos.andrade@ifpe.edu.br");

        loan = new Loan();
        loan.setId(1L);
        loan.setStudent(student);
        loan.setResponsibleProfessor(professor);
        loan.setCheckoutDate(LocalDateTime.now());
        loan.setExpectedReturnDate(LocalDateTime.now().plusDays(7));
        loan.setLoanStatus("in_progress");

        loanItem = new LoanItem();
        loanItem.setId(1L);
        loanItem.setLoan(loan);
        loanItem.setEquipment(equipment);
        loanItem.setCheckoutPhoto("checkout_photo.jpg");
        loanItem.setCheckoutCondition("GOOD");
        loanItem.setItemStatus("loaned");

        loan.setLoanItems(List.of(loanItem));
    }

    @Test
    void shouldReturnActiveLoans_WhenStudentExists() {
        // Arrange
        when(studentRepository.findByRegistrationNumber(registration))
                .thenReturn(Optional.of(student));
        when(loanRepository.findActiveLoansByStudent(student))
                .thenReturn(List.of(loan));

        // Act
        List<ActiveLoanDTO> result = studentService.findActiveLoansByRegistration(registration);

        // Assert
        assertThat(result)
                .isNotNull()
                .hasSize(1);

        ActiveLoanDTO loanDTO = result.get(0);
        assertThat(loanDTO.getLoanId()).isEqualTo(1L);
        assertThat(loanDTO.getLoanStatus()).isEqualTo("in_progress");
        assertThat(loanDTO.getItems()).hasSize(1);

        ActiveLoanItemDTO itemDTO = loanDTO.getItems().get(0);
        assertThat(itemDTO.getEquipmentId()).isEqualTo(1L);
        assertThat(itemDTO.getEquipmentName()).isEqualTo("Multímetro Digital");
        assertThat(itemDTO.getItemStatus()).isEqualTo("loaned");

        verify(studentRepository).findByRegistrationNumber(registration);
        verify(loanRepository).findActiveLoansByStudent(student);
    }

    @Test
    void shouldReturnEmptyList_WhenStudentHasNoActiveLoans() {
        // Arrange
        when(studentRepository.findByRegistrationNumber(registration))
                .thenReturn(Optional.of(student));
        when(loanRepository.findActiveLoansByStudent(student))
                .thenReturn(List.of());

        // Act
        List<ActiveLoanDTO> result = studentService.findActiveLoansByRegistration(registration);

        // Assert
        assertThat(result).isNotNull().isEmpty();
        verify(studentRepository).findByRegistrationNumber(registration);
        verify(loanRepository).findActiveLoansByStudent(student);
    }

    @Test
    void shouldThrowStudentNotFoundException_WhenStudentDoesNotExist() {
        // Arrange
        when(studentRepository.findByRegistrationNumber(registration))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> studentService.findActiveLoansByRegistration(registration))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining("Aluno não encontrado com matrícula: " + registration);

        verify(studentRepository).findByRegistrationNumber(registration);
        verify(loanRepository, never()).findActiveLoansByStudent(any());
    }

    @Test
    void shouldReturnStudent_WhenFoundByRegistrationNumber() {
        // Arrange
        when(studentRepository.findByRegistrationNumber(registration))
                .thenReturn(Optional.of(student));

        // Act
        StudentResponse result = studentService.findByRegistrationNumber(registration);

        // Assert
        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("João Silva");
        assertThat(result.registrationNumber()).isEqualTo(registration);
        assertThat(result.email()).isEqualTo("joao@email.com");
        assertThat(result.phone()).isEqualTo("1199999999");

        verify(studentRepository).findByRegistrationNumber(registration);
    }

    @Test
    void shouldThrowStudentNotFoundException_WhenRegistrationNumberHasNoStudent() {
        // Arrange
        String unknownRegistration = "9999999";
        when(studentRepository.findByRegistrationNumber(unknownRegistration))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> studentService.findByRegistrationNumber(unknownRegistration))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining(unknownRegistration);
    }

    @Test
    void shouldCreateStudent_WhenRegistrationNumberIsNew() {
        // Arrange
        String newRegistration = "2022050";
        StudentCreateRequest request = new StudentCreateRequest(
                "Maria Souza", newRegistration, "maria@email.com", "1188888888");

        when(studentRepository.findByRegistrationNumber(newRegistration))
                .thenReturn(Optional.empty());
        when(studentRepository.save(any(Student.class)))
                .thenAnswer(invocation -> {
                    Student saved = invocation.getArgument(0);
                    saved.setId(2L);
                    return saved;
                });

        // Act
        StudentResponse result = studentService.createStudent(request);

        // Assert
        assertThat(result.id()).isEqualTo(2L);
        assertThat(result.name()).isEqualTo("Maria Souza");
        assertThat(result.registrationNumber()).isEqualTo(newRegistration);
        assertThat(result.email()).isEqualTo("maria@email.com");
        assertThat(result.phone()).isEqualTo("1188888888");
        assertThat(result.reliabilityRate()).isEqualByComparingTo("100");
        assertThat(result.registrationDate()).isNotNull();

        verify(studentRepository).findByRegistrationNumber(newRegistration);
        verify(studentRepository).save(any(Student.class));
    }

    @Test
    void shouldThrowDuplicateRegistrationNumberException_WhenRegistrationNumberAlreadyExists() {
        // Arrange
        StudentCreateRequest request = new StudentCreateRequest(
                "Maria Souza", registration, "maria@email.com", "1188888888");

        when(studentRepository.findByRegistrationNumber(registration))
                .thenReturn(Optional.of(student));

        // Act & Assert
        assertThatThrownBy(() -> studentService.createStudent(request))
                .isInstanceOf(DuplicateRegistrationNumberException.class)
                .hasMessageContaining(registration);

        verify(studentRepository).findByRegistrationNumber(registration);
        verify(studentRepository, never()).save(any());
    }

    @Test
    void shouldReturnStudentSummaryWithProfessorAndOverdueFlag_WhenListingStudents() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(studentRepository.search(null, pageable))
                .thenReturn(new PageImpl<>(List.of(student)));
        when(loanRepository.findTopByStudentOrderByCheckoutDateDesc(student))
                .thenReturn(Optional.of(loan));
        when(loanRepository.hasOverdueLoan(eq(student), any())).thenReturn(true);

        // Act
        var result = studentService.findAll(null, pageable);

        // Assert
        assertThat(result.getContent()).hasSize(1);
        StudentSummaryDTO summary = result.getContent().get(0);
        assertThat(summary.getRegistrationNumber()).isEqualTo(registration);
        assertThat(summary.getProfessorName()).isEqualTo("Marcos Andrade");
        assertThat(summary.isOverdue()).isTrue();

        verify(loanRepository).findTopByStudentOrderByCheckoutDateDesc(student);
        verify(loanRepository).hasOverdueLoan(eq(student), any());
    }

    @Test
    void shouldReturnNullProfessor_WhenStudentNeverBorrowedEquipment() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(studentRepository.search("joão", pageable))
                .thenReturn(new PageImpl<>(List.of(student)));
        when(loanRepository.findTopByStudentOrderByCheckoutDateDesc(student))
                .thenReturn(Optional.empty());
        when(loanRepository.hasOverdueLoan(eq(student), any())).thenReturn(false);

        // Act
        var result = studentService.findAll("joão", pageable);

        // Assert
        StudentSummaryDTO summary = result.getContent().get(0);
        assertThat(summary.getProfessorName()).isNull();
        assertThat(summary.isOverdue()).isFalse();
    }

    @Test
    void shouldReturnCheckoutAndReturnEvents_WhenBuildingLoanHistory() {
        // Arrange
        Loan returnedLoan = new Loan();
        returnedLoan.setId(2L);
        returnedLoan.setStudent(student);
        returnedLoan.setResponsibleProfessor(professor);
        returnedLoan.setLoanStatus("returned");

        LoanItem returnedItem = new LoanItem();
        returnedItem.setId(2L);
        returnedItem.setLoan(returnedLoan);
        returnedItem.setEquipment(equipment);
        returnedItem.setItemStatus("returned");

        LoanReturn loanReturn = new LoanReturn();
        loanReturn.setId(1L);
        loanReturn.setLoanItem(returnedItem);
        loanReturn.setReturnDate(LocalDateTime.now().minusDays(1));
        loanReturn.setReturnCondition("Com avarias leves");
        loanReturn.setReturnPhoto("devolucao.jpg");
        loanReturn.setVerificationStatus("Funcionando normalmente");

        Pageable pageable = PageRequest.of(0, 10);

        when(studentRepository.findByRegistrationNumber(registration))
                .thenReturn(Optional.of(student));
        when(loanItemRepository.findByStudentRegistrationNumber(registration))
                .thenReturn(List.of(loanItem));
        when(loanReturnRepository.findByStudentRegistrationNumber(registration))
                .thenReturn(List.of(loanReturn));

        // Act
        Page<StudentLoanHistoryDTO> result =
                studentService.findLoanHistoryByRegistration(registration, pageable);

        // Assert
        assertThat(result.getContent()).hasSize(2);

        StudentLoanHistoryDTO checkoutEvent = result.getContent().stream()
                .filter(event -> "RETIRADA".equals(event.getEventType()))
                .findFirst()
                .orElseThrow();
        assertThat(checkoutEvent.getLoanId()).isEqualTo(1L);
        assertThat(checkoutEvent.getEquipmentName()).isEqualTo("Multímetro Digital");
        assertThat(checkoutEvent.getProfessorName()).isEqualTo("Marcos Andrade");
        assertThat(checkoutEvent.getReturnCondition()).isNull();

        StudentLoanHistoryDTO returnEvent = result.getContent().stream()
                .filter(event -> "DEVOLUCAO".equals(event.getEventType()))
                .findFirst()
                .orElseThrow();
        assertThat(returnEvent.getLoanId()).isEqualTo(2L);
        assertThat(returnEvent.getReturnCondition()).isEqualTo("Com avarias leves");

        verify(studentRepository).findByRegistrationNumber(registration);
    }

    @Test
    void shouldThrowStudentNotFoundException_WhenBuildingLoanHistoryForUnknownRegistration() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(studentRepository.findByRegistrationNumber(registration))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> studentService.findLoanHistoryByRegistration(registration, pageable))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining(registration);

        verify(loanItemRepository, never()).findByStudentRegistrationNumber(any());
    }
}