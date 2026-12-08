package com.labtrack.labtrack.service;

import com.labtrack.labtrack.dto.EquipmentHistoryDTO;
import com.labtrack.labtrack.dto.EquipmentRequestDTO;
import com.labtrack.labtrack.dto.EquipmentResponseDTO;
import com.labtrack.labtrack.dto.EquipmentStatusUpdateRequestDTO;
import com.labtrack.labtrack.exception.EquipmentDeletionNotAllowedException;
import com.labtrack.labtrack.exception.EquipmentNotFoundException;
import com.labtrack.labtrack.exception.EquipmentStatusChangeNotAllowedException;
import com.labtrack.labtrack.exception.EquipmentUpdateNotAllowedException;
import com.labtrack.labtrack.exception.EquipmentUnitNotFoundException;
import com.labtrack.labtrack.exception.ProjectNotFoundException;
import com.labtrack.labtrack.model.*;
import com.labtrack.labtrack.repository.EquipmentRepository;
import com.labtrack.labtrack.repository.EquipmentUnitRepository;
import com.labtrack.labtrack.repository.LoanItemRepository;
import com.labtrack.labtrack.repository.LoanReturnRepository;
import com.labtrack.labtrack.repository.ProjectRepository;
import com.labtrack.labtrack.repository.StatusHistoryRepository;
import com.labtrack.labtrack.repository.TechnicianRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EquipmentServiceTest {

    @Mock
    private EquipmentRepository equipmentRepository;

    @Mock
    private EquipmentUnitRepository equipmentUnitRepository;

    @Mock
    private LoanItemRepository loanItemRepository;

    @Mock
    private LoanReturnRepository loanReturnRepository;

    @Mock
    private StatusHistoryRepository statusHistoryRepository;

    @Mock
    private TechnicianRepository technicianRepository;

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private EquipmentService equipmentService;

    private Equipment equipment;
    private Professor professor;
    private Student studentA;
    private Student studentB;
    private Loan loanA;
    private Loan loanB;
    private LoanItem loanItemA;
    private LoanItem loanItemB;
    private LoanReturn loanReturnA;

    @BeforeEach
    void setUp() {
        equipment = new Equipment();
        equipment.setId(1L);
        equipment.setName("Osciloscópio");
        equipment.setIdentificationPhoto("osciloscopio.jpg");
        equipment.setCurrentStatus(EquipmentStatus.DISPONIVEL);

        professor = new Professor();
        professor.setId(1L);
        professor.setName("Carlos Lima");
        professor.setEmail("carlos.lima@labtrack.local");

        studentA = new Student();
        studentA.setId(1L);
        studentA.setName("Ana Souza");

        studentB = new Student();
        studentB.setId(2L);
        studentB.setName("Bruno Lima");

        loanA = new Loan();
        loanA.setId(10L);
        loanA.setStudent(studentA);
        loanA.setResponsibleProfessor(professor);
        loanA.setCheckoutDate(LocalDateTime.of(2026, 9, 1, 10, 0));
        loanA.setExpectedReturnDate(LocalDateTime.of(2026, 9, 8, 10, 0));
        loanA.setLoanStatus("returned");

        loanItemA = new LoanItem();
        loanItemA.setId(100L);
        loanItemA.setLoan(loanA);
        loanItemA.setEquipment(equipment);
        loanItemA.setItemStatus("returned");

        loanReturnA = new LoanReturn();
        loanReturnA.setId(1000L);
        loanReturnA.setLoanItem(loanItemA);
        loanReturnA.setReturnDate(LocalDateTime.of(2026, 9, 2, 9, 0));
        loanReturnA.setReturnCondition("GOOD");
        loanReturnA.setVerificationStatus("working");
        loanReturnA.setOverdue(false);

        loanB = new Loan();
        loanB.setId(11L);
        loanB.setStudent(studentB);
        loanB.setResponsibleProfessor(professor);
        loanB.setCheckoutDate(LocalDateTime.of(2026, 9, 5, 14, 0));
        loanB.setExpectedReturnDate(LocalDateTime.of(2026, 9, 12, 14, 0));
        loanB.setLoanStatus("in_progress");

        loanItemB = new LoanItem();
        loanItemB.setId(101L);
        loanItemB.setLoan(loanB);
        loanItemB.setEquipment(equipment);
        loanItemB.setItemStatus("loaned");
    }

    @Test
    void shouldCreateEquipment_WhenValidRequest() {
        // Arrange
        EquipmentRequestDTO request = buildCreateRequest(EquipmentStatus.MANUTENCAO);

        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> {
            Equipment saved = invocation.getArgument(0);
            saved.setId(1L);
            saved.setCreatedAt(LocalDateTime.of(2026, 9, 19, 10, 30));
            return saved;
        });

        // Act
        EquipmentResponseDTO response = equipmentService.createEquipment(request);

        // Assert
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getName()).isEqualTo("Multímetro Digital");
        assertThat(response.getCode()).isEqualTo("EQP-0001");
        assertThat(response.getIdentificationPhoto()).isEqualTo("foto.jpg");
        assertThat(response.getCurrentStatus()).isEqualTo(EquipmentStatus.MANUTENCAO);
        assertThat(response.getCategory()).isEqualTo("Medição");
        assertThat(response.getLaboratory()).isEqualTo("Laboratório de Eletrônica");
        assertThat(response.getQuantity()).isEqualTo(3);
        assertThat(response.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 9, 19, 10, 30));
    }

    @Test
    void shouldDefaultStatusToDisponivel_WhenRequestHasNoStatus() {
        // Arrange
        EquipmentRequestDTO request = buildCreateRequest(null);

        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> {
            Equipment saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        // Act
        EquipmentResponseDTO response = equipmentService.createEquipment(request);

        // Assert
        assertThat(response.getCurrentStatus()).isEqualTo(EquipmentStatus.DISPONIVEL);
    }

    @Test
    void shouldDefaultCategoryToSemCategoria_WhenRequestHasNoCategory() {
        // Arrange
        EquipmentRequestDTO request = buildCreateRequest(null);
        request.setCategory(null);

        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> {
            Equipment saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        // Act
        EquipmentResponseDTO response = equipmentService.createEquipment(request);

        // Assert
        assertThat(response.getCategory()).isEqualTo("Sem categoria");
    }

    @Test
    void shouldDefaultCategoryToSemCategoria_WhenRequestHasBlankCategory() {
        // Arrange
        EquipmentRequestDTO request = buildCreateRequest(null);
        request.setCategory("   ");

        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> {
            Equipment saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        // Act
        EquipmentResponseDTO response = equipmentService.createEquipment(request);

        // Assert
        assertThat(response.getCategory()).isEqualTo("Sem categoria");
    }

    @Test
    void shouldGenerateCodeFromGeneratedId_WhenCreatingEquipment() {
        // Arrange
        EquipmentRequestDTO request = buildCreateRequest(null);
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> {
            Equipment saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(42L);
            }
            return saved;
        });

        // Act
        EquipmentResponseDTO response = equipmentService.createEquipment(request);

        // Assert
        assertThat(response.getCode()).isEqualTo("EQP-0042");
        verify(equipmentRepository, times(2)).save(any(Equipment.class));
    }

    @Test
    void shouldLinkProject_WhenRequestHasProjectId() {
        // Arrange
        Professor professor = new Professor();
        professor.setId(2L);
        professor.setName("Marina Alves");

        Project project = new Project();
        project.setId(5L);
        project.setName("Sensores IoT");
        project.setProfessor(professor);

        EquipmentRequestDTO request = buildCreateRequest(null);
        request.setProjectId(5L);

        when(projectRepository.findById(5L)).thenReturn(Optional.of(project));
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> {
            Equipment saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        // Act
        EquipmentResponseDTO response = equipmentService.createEquipment(request);

        // Assert
        assertThat(response.getProject()).isNotNull();
        assertThat(response.getProject().getId()).isEqualTo(5L);
        assertThat(response.getProject().getName()).isEqualTo("Sensores IoT");
    }

    @Test
    void shouldThrowProjectNotFoundException_WhenCreatingWithUnknownProjectId() {
        // Arrange
        EquipmentRequestDTO request = buildCreateRequest(null);
        request.setProjectId(999L);

        when(projectRepository.findById(999L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.createEquipment(request))
                .isInstanceOf(ProjectNotFoundException.class)
                .hasMessageContaining("999");

        verify(equipmentRepository, never()).save(any(Equipment.class));
    }

    @Test
    void shouldMapProjectToResponseDTO_WhenEquipmentHasProject() {
        // Arrange
        Professor projectProfessor = new Professor();
        projectProfessor.setId(2L);
        projectProfessor.setName("Marina Alves");

        Project project = new Project();
        project.setId(5L);
        project.setName("Sensores IoT");
        project.setProfessor(projectProfessor);

        EquipmentRequestDTO request = buildCreateRequest(null);
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> {
            Equipment saved = invocation.getArgument(0);
            saved.setId(1L);
            saved.setProject(project);
            return saved;
        });

        // Act
        EquipmentResponseDTO response = equipmentService.createEquipment(request);

        // Assert
        assertThat(response.getProject()).isNotNull();
        assertThat(response.getProject().getId()).isEqualTo(5L);
        assertThat(response.getProject().getName()).isEqualTo("Sensores IoT");
        assertThat(response.getProject().getProfessorName()).isEqualTo("Marina Alves");
    }

    @Test
    void shouldReturnNullProject_WhenEquipmentHasNoProject() {
        // Arrange
        EquipmentRequestDTO request = buildCreateRequest(null);
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> {
            Equipment saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        // Act
        EquipmentResponseDTO response = equipmentService.createEquipment(request);

        // Assert
        assertThat(response.getProject()).isNull();
    }

    @Test
    void shouldSubtractLoanedItemsFromAvailableQuantity() {
        // Arrange
        EquipmentRequestDTO request = buildCreateRequest(null);

        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> {
            Equipment saved = invocation.getArgument(0);
            saved.setId(7L);
            return saved;
        });
        when(equipmentUnitRepository.countByEquipmentIdAndStatus(7L, EquipmentStatus.DISPONIVEL)).thenReturn(1L);

        // Act
        EquipmentResponseDTO response = equipmentService.createEquipment(request);

        // Assert
        assertThat(response.getQuantity()).isEqualTo(3);
        assertThat(response.getAvailableQuantity()).isEqualTo(1);
    }

    @Test
    void shouldReturnPagedEquipment_FilteredByStatusAndSearch() {
        // Arrange
        equipment.setId(1L);
        equipment.setQuantity(2);
        Page<Equipment> page = new PageImpl<>(List.of(equipment), PageRequest.of(0, 10), 1);

        when(equipmentRepository.search(EquipmentStatus.DISPONIVEL, "osc", null, PageRequest.of(0, 10)))
                .thenReturn(page);
        when(equipmentUnitRepository.countByEquipmentIdAndStatus(1L, EquipmentStatus.DISPONIVEL)).thenReturn(2L);

        // Act
        Page<EquipmentResponseDTO> result = equipmentService
                .findAll(EquipmentStatus.DISPONIVEL, "osc", null, PageRequest.of(0, 10));

        // Assert
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(1L);
        assertThat(result.getContent().get(0).getName()).isEqualTo("Osciloscópio");
    }

    @Test
    void shouldReturnEmptyPage_WhenNoEquipmentMatchesFilters() {
        // Arrange
        Page<Equipment> page = new PageImpl<>(List.of(), PageRequest.of(0, 10), 0);
        when(equipmentRepository.search(EquipmentStatus.INATIVO, null, null, PageRequest.of(0, 10)))
                .thenReturn(page);

        // Act
        Page<EquipmentResponseDTO> result = equipmentService
                .findAll(EquipmentStatus.INATIVO, null, null, PageRequest.of(0, 10));

        // Assert
        assertThat(result.getContent()).isEmpty();
    }

    @Test
    void shouldFilterByProjectId_WhenProjectExists() {
        // Arrange
        equipment.setId(1L);
        equipment.setQuantity(2);
        Page<Equipment> page = new PageImpl<>(List.of(equipment), PageRequest.of(0, 10), 1);

        when(projectRepository.existsById(5L)).thenReturn(true);
        when(equipmentRepository.search(null, null, 5L, PageRequest.of(0, 10))).thenReturn(page);
        when(equipmentUnitRepository.countByEquipmentIdAndStatus(1L, EquipmentStatus.DISPONIVEL)).thenReturn(2L);

        // Act
        Page<EquipmentResponseDTO> result = equipmentService
                .findAll(null, null, 5L, PageRequest.of(0, 10));

        // Assert
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(1L);
    }

    @Test
    void shouldThrowProjectNotFoundException_WhenProjectIdDoesNotExist() {
        // Arrange
        when(projectRepository.existsById(999L)).thenReturn(false);

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.findAll(null, null, 999L, PageRequest.of(0, 10)))
                .isInstanceOf(ProjectNotFoundException.class)
                .hasMessageContaining("999");

        verify(equipmentRepository, never()).search(any(), any(), any(), any());
    }

    @Test
    void shouldReturnEquipmentById_WhenFound() {
        // Arrange
        equipment.setQuantity(2);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.countByEquipmentIdAndStatus(1L, EquipmentStatus.DISPONIVEL)).thenReturn(2L);

        // Act
        EquipmentResponseDTO response = equipmentService.findById(1L);

        // Assert
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getName()).isEqualTo("Osciloscópio");
    }

    @Test
    void shouldThrowEquipmentNotFoundException_WhenFindByIdUnknown() {
        // Arrange
        when(equipmentRepository.findById(999L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.findById(999L))
                .isInstanceOf(EquipmentNotFoundException.class);
    }

    @Test
    void shouldDeleteEquipmentAndItsStatusHistory_WhenNoActiveLoanAndNoLoanHistory() {
        // Arrange
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(loanItemRepository.existsByEquipmentIdAndItemStatus(1L, "loaned")).thenReturn(false);
        when(loanItemRepository.existsByEquipmentId(1L)).thenReturn(false);

        // Act
        equipmentService.deleteEquipment(1L);

        // Assert
        verify(statusHistoryRepository).deleteByEquipmentId(1L);
        verify(equipmentRepository).delete(equipment);
    }

    @Test
    void shouldThrowEquipmentNotFoundException_WhenDeletingUnknownEquipment() {
        // Arrange
        when(equipmentRepository.findById(999L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.deleteEquipment(999L))
                .isInstanceOf(EquipmentNotFoundException.class);

        verify(equipmentRepository, never()).delete(any(Equipment.class));
    }

    @Test
    void shouldRejectDeletion_WhenStatusIsEmprestado() {
        // Arrange
        equipment.setCurrentStatus(EquipmentStatus.EMPRESTADO);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.deleteEquipment(1L))
                .isInstanceOf(EquipmentDeletionNotAllowedException.class)
                .hasMessageContaining("empréstimo ativo");

        verifyNothingDeleted();
    }

    @Test
    void shouldRejectDeletion_WhenLoanItemIsLoanedEvenIfStatusIsDisponivel() {
        // Arrange
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(loanItemRepository.existsByEquipmentIdAndItemStatus(1L, "loaned")).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.deleteEquipment(1L))
                .isInstanceOf(EquipmentDeletionNotAllowedException.class)
                .hasMessageContaining("empréstimo ativo");

        verifyNothingDeleted();
    }

    @Test
    void shouldRejectDeletion_WhenEquipmentHasLoanHistory() {
        // Arrange
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(loanItemRepository.existsByEquipmentIdAndItemStatus(1L, "loaned")).thenReturn(false);
        when(loanItemRepository.existsByEquipmentId(1L)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.deleteEquipment(1L))
                .isInstanceOf(EquipmentDeletionNotAllowedException.class)
                .hasMessageContaining("histórico de empréstimos");

        verifyNothingDeleted();
    }

    @Test
    void shouldUpdateStatusAndRecordHistory_WhenChangeIsAllowed() {
        // Arrange
        Technician technician = new Technician();
        technician.setLogin("tecnico.teste");
        equipment.setQuantity(1);
        EquipmentUnit unit = buildUnit(equipment, 1, EquipmentStatus.DISPONIVEL);
        EquipmentStatusUpdateRequestDTO request = buildStatusRequest(EquipmentStatus.MANUTENCAO, "Display com defeito");

        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(1L)).thenReturn(List.of(unit));
        when(technicianRepository.findByLogin("tecnico.teste")).thenReturn(Optional.of(technician));
        when(equipmentRepository.save(equipment)).thenReturn(equipment);

        // Act
        EquipmentResponseDTO response = equipmentService.updateStatus(1L, request, "tecnico.teste");

        // Assert
        assertThat(response.getCurrentStatus()).isEqualTo(EquipmentStatus.MANUTENCAO);
        assertThat(unit.getStatus()).isEqualTo(EquipmentStatus.MANUTENCAO);

        ArgumentCaptor<StatusHistory> captor = ArgumentCaptor.forClass(StatusHistory.class);
        verify(statusHistoryRepository).save(captor.capture());
        StatusHistory history = captor.getValue();
        assertThat(history.getEquipment()).isSameAs(equipment);
        assertThat(history.getPreviousStatus()).isEqualTo("DISPONIVEL");
        assertThat(history.getNewStatus()).isEqualTo("MANUTENCAO");
        assertThat(history.getReason()).isEqualTo("Unidade #1 — Display com defeito");
        assertThat(history.getTechnician()).isSameAs(technician);
        assertThat(history.getChangeDate()).isNotNull();
    }

    @Test
    void shouldChangeOnlyFreeUnits_WhenEquipmentHasSomeUnitsLoaned() {
        // Arrange: 1 de 2 unidades emprestada; a ação em massa só deve afetar a unidade livre.
        Technician technician = new Technician();
        technician.setLogin("tecnico.teste");
        equipment.setQuantity(2);
        EquipmentUnit freeUnit = buildUnit(equipment, 1, EquipmentStatus.DISPONIVEL);
        EquipmentUnit loanedUnit = buildUnit(equipment, 2, EquipmentStatus.EMPRESTADO);

        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(1L))
                .thenReturn(List.of(freeUnit, loanedUnit));
        when(technicianRepository.findByLogin("tecnico.teste")).thenReturn(Optional.of(technician));
        when(equipmentRepository.save(equipment)).thenReturn(equipment);

        // Act
        EquipmentResponseDTO response = equipmentService.updateStatus(
                1L, buildStatusRequest(EquipmentStatus.MANUTENCAO, null), "tecnico.teste");

        // Assert: agregado continua EMPRESTADO (a unidade emprestada tem prioridade sobre MANUTENCAO).
        assertThat(freeUnit.getStatus()).isEqualTo(EquipmentStatus.MANUTENCAO);
        assertThat(loanedUnit.getStatus()).isEqualTo(EquipmentStatus.EMPRESTADO);
        assertThat(response.getCurrentStatus()).isEqualTo(EquipmentStatus.EMPRESTADO);
    }

    @Test
    void shouldNotRecordHistory_WhenStatusIsUnchanged() {
        // Arrange
        equipment.setQuantity(1);
        EquipmentUnit unit = buildUnit(equipment, 1, EquipmentStatus.DISPONIVEL);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(1L)).thenReturn(List.of(unit));
        when(technicianRepository.findByLogin("tecnico.teste"))
                .thenReturn(Optional.of(new Technician()));

        // Act
        EquipmentResponseDTO response = equipmentService.updateStatus(
                1L, buildStatusRequest(EquipmentStatus.DISPONIVEL, null), "tecnico.teste");

        // Assert
        assertThat(response.getCurrentStatus()).isEqualTo(EquipmentStatus.DISPONIVEL);
        verify(statusHistoryRepository, never()).save(any(StatusHistory.class));
        verify(equipmentUnitRepository, never()).save(any(EquipmentUnit.class));
        verify(equipmentRepository, never()).save(any(Equipment.class));
    }

    @Test
    void shouldThrowEquipmentNotFoundException_WhenUpdatingStatusOfUnknownEquipment() {
        // Arrange
        when(equipmentRepository.findById(999L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.updateStatus(
                999L, buildStatusRequest(EquipmentStatus.MANUTENCAO, null), "tecnico.teste"))
                .isInstanceOf(EquipmentNotFoundException.class);
    }

    @Test
    void shouldRejectStatusChange_WhenNewStatusIsEmprestado() {
        // Arrange
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.updateStatus(
                1L, buildStatusRequest(EquipmentStatus.EMPRESTADO, null), "tecnico.teste"))
                .isInstanceOf(EquipmentStatusChangeNotAllowedException.class)
                .hasMessageContaining("EMPRESTADO");

        verify(statusHistoryRepository, never()).save(any(StatusHistory.class));
    }

    @Test
    void shouldRejectStatusChange_WhenEquipmentStatusIsEmprestado() {
        // Arrange: única unidade, emprestada — não há unidade livre pra mudar de status.
        equipment.setCurrentStatus(EquipmentStatus.EMPRESTADO);
        equipment.setQuantity(1);
        EquipmentUnit unit = buildUnit(equipment, 1, EquipmentStatus.EMPRESTADO);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(1L)).thenReturn(List.of(unit));

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.updateStatus(
                1L, buildStatusRequest(EquipmentStatus.DISPONIVEL, null), "tecnico.teste"))
                .isInstanceOf(EquipmentStatusChangeNotAllowedException.class)
                .hasMessageContaining("empréstimo ativo");

        verify(statusHistoryRepository, never()).save(any(StatusHistory.class));
    }

    private EquipmentStatusUpdateRequestDTO buildStatusRequest(EquipmentStatus status, String reason) {
        return EquipmentStatusUpdateRequestDTO.builder().status(status).reason(reason).build();
    }

    private EquipmentUnit buildUnit(Equipment ofEquipment, int unitNumber, EquipmentStatus status) {
        EquipmentUnit unit = new EquipmentUnit();
        unit.setId((long) unitNumber);
        unit.setEquipment(ofEquipment);
        unit.setUnitNumber(unitNumber);
        unit.setStatus(status);
        return unit;
    }

    private void verifyNothingDeleted() {
        verify(statusHistoryRepository, never()).deleteByEquipmentId(anyLong());
        verify(equipmentRepository, never()).delete(any(Equipment.class));
    }

    private EquipmentRequestDTO buildCreateRequest(EquipmentStatus status) {
        return EquipmentRequestDTO.builder()
                .name("Multímetro Digital")
                .identificationPhoto("foto.jpg")
                .currentStatus(status)
                .category("Medição")
                .laboratory("Laboratório de Eletrônica")
                .quantity(3)
                .build();
    }

    @Test
    void shouldReturnEventsOrderedByDateDescendingAndPaginated_WhenEquipmentHasLoans() {
        // Arrange
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(loanItemRepository.findByEquipmentId(1L)).thenReturn(List.of(loanItemA, loanItemB));
        when(loanReturnRepository.findByEquipmentId(1L)).thenReturn(List.of(loanReturnA));

        Pageable pageable = PageRequest.of(0, 2);

        // Act
        Page<EquipmentHistoryDTO> result = equipmentService.findLoanHistoryByEquipmentId(1L, pageable);

        // Assert
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.getContent()).hasSize(2);

        EquipmentHistoryDTO first = result.getContent().get(0);
        assertThat(first.getEventType()).isEqualTo("RETIRADA");
        assertThat(first.getLoanId()).isEqualTo(11L);
        assertThat(first.getStudentName()).isEqualTo("Bruno Lima");
        assertThat(first.getProfessorName()).isEqualTo("Carlos Lima");
        assertThat(first.getEventDate()).isEqualTo(LocalDateTime.of(2026, 9, 5, 14, 0));
        assertThat(first.getQuantity()).isEqualTo(1);

        EquipmentHistoryDTO second = result.getContent().get(1);
        assertThat(second.getEventType()).isEqualTo("DEVOLUCAO");
        assertThat(second.getLoanId()).isEqualTo(10L);
        assertThat(second.getStudentName()).isEqualTo("Ana Souza");
        assertThat(second.getEventDate()).isEqualTo(LocalDateTime.of(2026, 9, 2, 9, 0));
        assertThat(second.getQuantity()).isEqualTo(1);
    }

    @Test
    void shouldReturnSecondPage_WithRemainingEvent() {
        // Arrange
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(loanItemRepository.findByEquipmentId(1L)).thenReturn(List.of(loanItemA, loanItemB));
        when(loanReturnRepository.findByEquipmentId(1L)).thenReturn(List.of(loanReturnA));

        Pageable pageable = PageRequest.of(1, 2);

        // Act
        Page<EquipmentHistoryDTO> result = equipmentService.findLoanHistoryByEquipmentId(1L, pageable);

        // Assert
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getEventType()).isEqualTo("RETIRADA");
        assertThat(result.getContent().get(0).getLoanId()).isEqualTo(10L);
        assertThat(result.getContent().get(0).getQuantity()).isEqualTo(1);
    }

    @Test
    void shouldGroupMultipleUnitsCheckedOutTogether_IntoOneEventWithQuantity() {
        // Arrange
        LoanItem loanItemB2 = new LoanItem();
        loanItemB2.setId(102L);
        loanItemB2.setLoan(loanB);
        loanItemB2.setEquipment(equipment);
        loanItemB2.setItemStatus("loaned");

        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(loanItemRepository.findByEquipmentId(1L)).thenReturn(List.of(loanItemB, loanItemB2));
        when(loanReturnRepository.findByEquipmentId(1L)).thenReturn(List.of());

        // Act
        Page<EquipmentHistoryDTO> result = equipmentService
                .findLoanHistoryByEquipmentId(1L, PageRequest.of(0, 10));

        // Assert
        assertThat(result.getContent()).hasSize(1);
        EquipmentHistoryDTO event = result.getContent().get(0);
        assertThat(event.getEventType()).isEqualTo("RETIRADA");
        assertThat(event.getLoanId()).isEqualTo(11L);
        assertThat(event.getQuantity()).isEqualTo(2);
    }

    @Test
    void shouldGroupReturnsOnSameLoanAndDate_IntoOneEventWithQuantity() {
        // Arrange
        LoanItem loanItemA2 = new LoanItem();
        loanItemA2.setId(103L);
        loanItemA2.setLoan(loanA);
        loanItemA2.setEquipment(equipment);
        loanItemA2.setItemStatus("returned");

        LoanReturn loanReturnA2 = new LoanReturn();
        loanReturnA2.setId(1001L);
        loanReturnA2.setLoanItem(loanItemA2);
        loanReturnA2.setReturnDate(loanReturnA.getReturnDate());
        loanReturnA2.setReturnCondition("GOOD");
        loanReturnA2.setVerificationStatus("working");
        loanReturnA2.setOverdue(false);

        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(loanItemRepository.findByEquipmentId(1L)).thenReturn(List.of());
        when(loanReturnRepository.findByEquipmentId(1L)).thenReturn(List.of(loanReturnA, loanReturnA2));

        // Act
        Page<EquipmentHistoryDTO> result = equipmentService
                .findLoanHistoryByEquipmentId(1L, PageRequest.of(0, 10));

        // Assert
        assertThat(result.getContent()).hasSize(1);
        EquipmentHistoryDTO event = result.getContent().get(0);
        assertThat(event.getEventType()).isEqualTo("DEVOLUCAO");
        assertThat(event.getLoanId()).isEqualTo(10L);
        assertThat(event.getQuantity()).isEqualTo(2);
    }

    @Test
    void shouldNotGroupReturnsOnDifferentDates_EvenIfSameLoan() {
        // Arrange
        LoanItem loanItemA2 = new LoanItem();
        loanItemA2.setId(103L);
        loanItemA2.setLoan(loanA);
        loanItemA2.setEquipment(equipment);
        loanItemA2.setItemStatus("returned");

        LoanReturn loanReturnA2 = new LoanReturn();
        loanReturnA2.setId(1001L);
        loanReturnA2.setLoanItem(loanItemA2);
        loanReturnA2.setReturnDate(loanReturnA.getReturnDate().plusDays(1));
        loanReturnA2.setReturnCondition("GOOD");
        loanReturnA2.setVerificationStatus("working");
        loanReturnA2.setOverdue(false);

        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(loanItemRepository.findByEquipmentId(1L)).thenReturn(List.of());
        when(loanReturnRepository.findByEquipmentId(1L)).thenReturn(List.of(loanReturnA, loanReturnA2));

        // Act
        Page<EquipmentHistoryDTO> result = equipmentService
                .findLoanHistoryByEquipmentId(1L, PageRequest.of(0, 10));

        // Assert
        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent()).allSatisfy(event -> assertThat(event.getQuantity()).isEqualTo(1));
    }

    @Test
    void shouldReturnEmptyPage_WithoutOverflow_WhenOffsetExceedsIntRange() {
        // Arrange
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(loanItemRepository.findByEquipmentId(1L)).thenReturn(List.of(loanItemA, loanItemB));
        when(loanReturnRepository.findByEquipmentId(1L)).thenReturn(List.of(loanReturnA));

        // offset = 500_000 * 5_000 = 2_500_000_000, que estoura pra negativo se
        // for truncado direto pra int (2_500_000_000 - 2^32 = -1_794_967_296)
        Pageable pageable = PageRequest.of(500_000, 5_000);

        // Act
        Page<EquipmentHistoryDTO> result = equipmentService.findLoanHistoryByEquipmentId(1L, pageable);

        // Assert
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isEqualTo(3);
    }

    @Test
    void shouldReturnEmptyPage_WhenEquipmentHasNoLoans() {
        // Arrange
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(loanItemRepository.findByEquipmentId(1L)).thenReturn(List.of());
        when(loanReturnRepository.findByEquipmentId(1L)).thenReturn(List.of());

        // Act
        Page<EquipmentHistoryDTO> result = equipmentService
                .findLoanHistoryByEquipmentId(1L, PageRequest.of(0, 10));

        // Assert
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    @Test
    void shouldThrowEquipmentNotFoundException_WhenEquipmentDoesNotExist() {
        // Arrange
        when(equipmentRepository.findById(1L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.findLoanHistoryByEquipmentId(1L, PageRequest.of(0, 10)))
                .isInstanceOf(EquipmentNotFoundException.class)
                .hasMessageContaining("Equipamento não encontrado com id: 1");

        verify(loanItemRepository, never()).findByEquipmentId(any());
        verify(loanReturnRepository, never()).findByEquipmentId(any());
    }

    private EquipmentRequestDTO updateRequest(Integer quantity, Long projectId) {
        return EquipmentRequestDTO.builder()
                .name("Osciloscópio Digital")
                .identificationPhoto("novo.jpg")
                .category("Medição")
                .laboratory("Laboratório de Eletrônica")
                .quantity(quantity)
                .projectId(projectId)
                .build();
    }

    @Test
    void shouldUpdateEquipmentData_KeepingCodeAndStatus() {
        // Arrange
        equipment.setCode("EQP-0001");
        equipment.setCurrentStatus(EquipmentStatus.MANUTENCAO);
        equipment.setQuantity(3);
        EquipmentUnit unit = buildUnit(equipment, 1, EquipmentStatus.MANUTENCAO);
        Project project = new Project();
        project.setId(5L);
        project.setName("Sensores IoT");
        project.setProfessor(professor);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(projectRepository.findById(5L)).thenReturn(Optional.of(project));
        // Mesma quantidade (3): adjustUnitCount não cria/remove unidade nenhuma, e a única
        // unidade continua MANUTENCAO — isolando este teste do recálculo do agregado, coberto
        // em shouldSetAggregateToDisponivel_WhenIncreasingQuantityAddsFreeUnits.
        when(equipmentUnitRepository.countByEquipmentIdAndStatus(1L, EquipmentStatus.EMPRESTADO)).thenReturn(0L);
        when(equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(1L)).thenReturn(List.of(unit));
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        EquipmentResponseDTO response = equipmentService.updateEquipment(1L, updateRequest(3, 5L));

        // Assert
        assertThat(response.getName()).isEqualTo("Osciloscópio Digital");
        assertThat(response.getIdentificationPhoto()).isEqualTo("novo.jpg");
        assertThat(response.getQuantity()).isEqualTo(3);
        assertThat(response.getCode()).isEqualTo("EQP-0001");
        assertThat(response.getCurrentStatus()).isEqualTo(EquipmentStatus.MANUTENCAO);
        assertThat(equipment.getProject()).isSameAs(project);
    }

    @Test
    void shouldIgnoreStatusInUpdateRequest() {
        // Arrange
        equipment.setQuantity(1);
        EquipmentUnit unit = buildUnit(equipment, 1, EquipmentStatus.DISPONIVEL);
        EquipmentRequestDTO request = updateRequest(1, null);
        request.setCurrentStatus(EquipmentStatus.INATIVO);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(1L)).thenReturn(List.of(unit));
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        equipmentService.updateEquipment(1L, request);

        // Assert
        assertThat(equipment.getCurrentStatus()).isEqualTo(EquipmentStatus.DISPONIVEL);
    }

    @Test
    void shouldRemoveProjectLink_WhenUpdateRequestHasNoProjectId() {
        // Arrange
        equipment.setProject(new Project());
        equipment.setQuantity(1);
        EquipmentUnit unit = buildUnit(equipment, 1, EquipmentStatus.DISPONIVEL);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(1L)).thenReturn(List.of(unit));
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        equipmentService.updateEquipment(1L, updateRequest(1, null));

        // Assert
        assertThat(equipment.getProject()).isNull();
    }

    @Test
    void shouldUseDefaultCategory_WhenUpdateRequestCategoryIsBlank() {
        // Arrange
        equipment.setQuantity(1);
        EquipmentUnit unit = buildUnit(equipment, 1, EquipmentStatus.DISPONIVEL);
        EquipmentRequestDTO request = updateRequest(1, null);
        request.setCategory("  ");
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(1L)).thenReturn(List.of(unit));
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        equipmentService.updateEquipment(1L, request);

        // Assert
        assertThat(equipment.getCategory()).isEqualTo("Sem categoria");
    }

    @Test
    void shouldAcceptQuantityEqualToLoanedUnits() {
        // Arrange: quantidade não muda (2 pra 2) — todas emprestadas, nenhuma unidade a ajustar.
        equipment.setQuantity(2);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.countByEquipmentIdAndStatus(1L, EquipmentStatus.EMPRESTADO)).thenReturn(2L);
        when(equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(1L)).thenReturn(List.of(
                buildUnit(equipment, 1, EquipmentStatus.EMPRESTADO),
                buildUnit(equipment, 2, EquipmentStatus.EMPRESTADO)));
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        EquipmentResponseDTO response = equipmentService.updateEquipment(1L, updateRequest(2, null));

        // Assert
        assertThat(response.getQuantity()).isEqualTo(2);
    }

    @Test
    void shouldRejectUpdate_WhenQuantityIsBelowLoanedUnits() {
        // Arrange
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.countByEquipmentIdAndStatus(1L, EquipmentStatus.EMPRESTADO)).thenReturn(3L);

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.updateEquipment(1L, updateRequest(2, null)))
                .isInstanceOf(EquipmentUpdateNotAllowedException.class)
                .hasMessageContaining("3 unidade(s) emprestada(s)");

        verify(equipmentRepository, never()).save(any(Equipment.class));
    }

    @Test
    void shouldThrowEquipmentNotFound_WhenUpdatingMissingEquipment() {
        // Arrange
        when(equipmentRepository.findById(999L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.updateEquipment(999L, updateRequest(1, null)))
                .isInstanceOf(EquipmentNotFoundException.class);

        verify(equipmentRepository, never()).save(any(Equipment.class));
    }

    @Test
    void shouldThrowProjectNotFound_WhenUpdatingWithUnknownProject() {
        // Arrange
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(projectRepository.findById(77L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.updateEquipment(1L, updateRequest(1, 77L)))
                .isInstanceOf(ProjectNotFoundException.class);

        verify(equipmentRepository, never()).save(any(Equipment.class));
    }

    @Test
    void shouldSetAggregateToDisponivel_WhenIncreasingQuantityAddsFreeUnits() {
        // Arrange: equipamento MANUTENCAO (1 unidade) ganha 2 unidades novas (DISPONIVEL) ao
        // aumentar qtdTotal de 1 pra 3 — passa a ter unidade livre, então o agregado vira DISPONIVEL.
        equipment.setCurrentStatus(EquipmentStatus.MANUTENCAO);
        equipment.setQuantity(1);
        EquipmentUnit existing = buildUnit(equipment, 1, EquipmentStatus.MANUTENCAO);
        EquipmentUnit newUnit2 = buildUnit(equipment, 2, EquipmentStatus.DISPONIVEL);
        EquipmentUnit newUnit3 = buildUnit(equipment, 3, EquipmentStatus.DISPONIVEL);

        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.countByEquipmentIdAndStatus(1L, EquipmentStatus.EMPRESTADO)).thenReturn(0L);
        when(equipmentUnitRepository.findTopByEquipmentIdOrderByUnitNumberDesc(1L))
                .thenReturn(Optional.of(existing));
        // Simula o estado real após adjustUnitCount criar as 2 unidades novas.
        when(equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(1L))
                .thenReturn(List.of(existing, newUnit2, newUnit3));
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        EquipmentResponseDTO response = equipmentService.updateEquipment(1L, updateRequest(3, null));

        // Assert
        assertThat(response.getCurrentStatus()).isEqualTo(EquipmentStatus.DISPONIVEL);
        verify(equipmentUnitRepository, times(2)).save(any(EquipmentUnit.class));
    }

    @Test
    void shouldRemoveDisponivelUnitsFirst_WhenDecreasingQuantity() {
        // Arrange: 3 unidades (1 MANUTENCAO + 2 DISPONIVEL), reduzindo qtdTotal de 3 pra 2 —
        // deve remover 1 unidade DISPONIVEL, nunca a MANUTENCAO.
        equipment.setQuantity(3);
        EquipmentUnit maintenance = buildUnit(equipment, 1, EquipmentStatus.MANUTENCAO);
        EquipmentUnit free1 = buildUnit(equipment, 2, EquipmentStatus.DISPONIVEL);
        EquipmentUnit free2 = buildUnit(equipment, 3, EquipmentStatus.DISPONIVEL);

        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.countByEquipmentIdAndStatus(1L, EquipmentStatus.EMPRESTADO)).thenReturn(0L);
        when(equipmentUnitRepository.findByEquipmentIdAndStatusOrderByUnitNumberDesc(1L, EquipmentStatus.DISPONIVEL))
                .thenReturn(List.of(free2, free1));
        when(equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(1L))
                .thenReturn(List.of(maintenance, free1));
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        equipmentService.updateEquipment(1L, updateRequest(2, null));

        // Assert
        verify(equipmentUnitRepository).deleteAll(List.of(free2));
    }

    @Test
    void shouldRejectUpdate_WhenNotEnoughRemovableUnitsToDecreaseQuantity() {
        // Arrange: 2 unidades, ambas emprestadas — não é possível remover nenhuma pra chegar a 1.
        equipment.setQuantity(2);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.countByEquipmentIdAndStatus(1L, EquipmentStatus.EMPRESTADO)).thenReturn(0L);
        when(equipmentUnitRepository.findByEquipmentIdAndStatusOrderByUnitNumberDesc(any(), any()))
                .thenReturn(List.of());

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.updateEquipment(1L, updateRequest(1, null)))
                .isInstanceOf(EquipmentUpdateNotAllowedException.class);

        verify(equipmentUnitRepository, never()).deleteAll(any());
    }

    @Test
    void shouldListUnitsOrderedByUnitNumber() {
        // Arrange
        equipment.setQuantity(2);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(1L)).thenReturn(List.of(
                buildUnit(equipment, 1, EquipmentStatus.DISPONIVEL),
                buildUnit(equipment, 2, EquipmentStatus.MANUTENCAO)));

        // Act
        List<com.labtrack.labtrack.dto.EquipmentUnitDTO> units = equipmentService.listUnits(1L);

        // Assert
        assertThat(units).hasSize(2);
        assertThat(units.get(0).getUnitNumber()).isEqualTo(1);
        assertThat(units.get(0).getStatus()).isEqualTo(EquipmentStatus.DISPONIVEL);
        assertThat(units.get(1).getUnitNumber()).isEqualTo(2);
        assertThat(units.get(1).getStatus()).isEqualTo(EquipmentStatus.MANUTENCAO);
    }

    @Test
    void shouldThrowEquipmentNotFoundException_WhenListingUnitsOfUnknownEquipment() {
        // Arrange
        when(equipmentRepository.findById(999L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.listUnits(999L))
                .isInstanceOf(EquipmentNotFoundException.class);
    }

    @Test
    void shouldUpdateOnlyOneUnitStatus_LeavingOtherUnitsUntouched() {
        // Arrange: 1 de 2 ferros de solda idênticos quebrou — só a unidade 2 deve mudar.
        Technician technician = new Technician();
        technician.setLogin("tecnico.teste");
        EquipmentUnit unit1 = buildUnit(equipment, 1, EquipmentStatus.DISPONIVEL);
        EquipmentUnit unit2 = buildUnit(equipment, 2, EquipmentStatus.DISPONIVEL);

        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.findById(2L)).thenReturn(Optional.of(unit2));
        when(equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(1L)).thenReturn(List.of(unit1, unit2));
        when(technicianRepository.findByLogin("tecnico.teste")).thenReturn(Optional.of(technician));

        // Act
        com.labtrack.labtrack.dto.EquipmentUnitDTO response = equipmentService.updateUnitStatus(
                1L, 2L, buildStatusRequest(EquipmentStatus.DANIFICADO, "Ponta quebrada"), "tecnico.teste");

        // Assert
        assertThat(response.getStatus()).isEqualTo(EquipmentStatus.DANIFICADO);
        assertThat(unit2.getStatus()).isEqualTo(EquipmentStatus.DANIFICADO);
        assertThat(unit1.getStatus()).isEqualTo(EquipmentStatus.DISPONIVEL);
        // A outra unidade segue DISPONIVEL, então o agregado do equipamento continua DISPONIVEL.
        assertThat(equipment.getCurrentStatus()).isEqualTo(EquipmentStatus.DISPONIVEL);

        ArgumentCaptor<StatusHistory> captor = ArgumentCaptor.forClass(StatusHistory.class);
        verify(statusHistoryRepository).save(captor.capture());
        assertThat(captor.getValue().getReason()).isEqualTo("Unidade #2 — Ponta quebrada");
    }

    @Test
    void shouldRejectUnitStatusChange_WhenUnitIsCurrentlyLoaned() {
        // Arrange
        EquipmentUnit unit = buildUnit(equipment, 1, EquipmentStatus.EMPRESTADO);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.findById(1L)).thenReturn(Optional.of(unit));

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.updateUnitStatus(
                1L, 1L, buildStatusRequest(EquipmentStatus.MANUTENCAO, null), "tecnico.teste"))
                .isInstanceOf(EquipmentStatusChangeNotAllowedException.class)
                .hasMessageContaining("empréstimo ativo");

        verify(statusHistoryRepository, never()).save(any(StatusHistory.class));
    }

    @Test
    void shouldRejectUnitStatusChange_WhenNewStatusIsEmprestado() {
        // Arrange
        EquipmentUnit unit = buildUnit(equipment, 1, EquipmentStatus.DISPONIVEL);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.findById(1L)).thenReturn(Optional.of(unit));

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.updateUnitStatus(
                1L, 1L, buildStatusRequest(EquipmentStatus.EMPRESTADO, null), "tecnico.teste"))
                .isInstanceOf(EquipmentStatusChangeNotAllowedException.class)
                .hasMessageContaining("EMPRESTADO");
    }

    @Test
    void shouldThrowEquipmentUnitNotFoundException_WhenUnitDoesNotBelongToEquipment() {
        // Arrange: a unidade existe, mas pertence a outro equipamento.
        Equipment otherEquipment = new Equipment();
        otherEquipment.setId(2L);
        EquipmentUnit unit = buildUnit(otherEquipment, 1, EquipmentStatus.DISPONIVEL);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment));
        when(equipmentUnitRepository.findById(1L)).thenReturn(Optional.of(unit));

        // Act & Assert
        assertThatThrownBy(() -> equipmentService.updateUnitStatus(
                1L, 1L, buildStatusRequest(EquipmentStatus.MANUTENCAO, null), "tecnico.teste"))
                .isInstanceOf(EquipmentUnitNotFoundException.class);
    }
}
