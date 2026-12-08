package com.labtrack.labtrack.service;

import com.labtrack.labtrack.dto.LoanItemRequestDTO;
import com.labtrack.labtrack.dto.LoanRequestDTO;
import com.labtrack.labtrack.dto.LoanResponseDTO;
import com.labtrack.labtrack.dto.LoanReturnRequestDTO;
import com.labtrack.labtrack.dto.LoanSummaryDTO;
import com.labtrack.labtrack.dto.LoanUpdateRequestDTO;
import com.labtrack.labtrack.dto.OverdueLoanDTO;
import com.labtrack.labtrack.exception.EquipmentNotAvailableException;
import com.labtrack.labtrack.exception.EquipmentNotFoundException;
import com.labtrack.labtrack.exception.LoanNotAllowedException;
import com.labtrack.labtrack.exception.LoanNotFoundException;
import com.labtrack.labtrack.exception.LoanUpdateNotAllowedException;
import com.labtrack.labtrack.exception.ProfessorNotFoundException;
import com.labtrack.labtrack.model.Equipment;
import com.labtrack.labtrack.model.EquipmentStatus;
import com.labtrack.labtrack.model.EquipmentUnit;
import com.labtrack.labtrack.model.Loan;
import com.labtrack.labtrack.model.LoanItem;
import com.labtrack.labtrack.model.LoanReturn;
import com.labtrack.labtrack.model.Professor;
import com.labtrack.labtrack.model.Student;
import com.labtrack.labtrack.model.Technician;
import com.labtrack.labtrack.repository.EquipmentRepository;
import com.labtrack.labtrack.repository.EquipmentUnitRepository;
import com.labtrack.labtrack.repository.LoanItemRepository;
import com.labtrack.labtrack.repository.LoanRepository;
import com.labtrack.labtrack.repository.LoanReturnRepository;
import com.labtrack.labtrack.repository.ProfessorRepository;
import com.labtrack.labtrack.repository.TechnicianRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

    @Mock
    private LoanRepository loanRepository;
    @Mock
    private LoanItemRepository loanItemRepository;
    @Mock
    private LoanReturnRepository loanReturnRepository;
    @Mock
    private EquipmentRepository equipmentRepository;
    @Mock
    private EquipmentUnitRepository equipmentUnitRepository;
    @Mock
    private EquipmentService equipmentService;
    @Mock
    private ProfessorRepository professorRepository;
    @Mock
    private TechnicianRepository technicianRepository;
    @Mock
    private StudentService studentService;

    @InjectMocks
    private LoanService loanService;

    private Professor professor;
    private Technician technician;
    private Student student;
    private Equipment equipment;

    @BeforeEach
    void setUp() {
        professor = new Professor();
        professor.setId(10L);
        professor.setName("Carlos Lima");

        technician = new Technician();
        technician.setId(5L);
        technician.setLogin("tecnico.teste");
        technician.setName("Técnico");

        student = new Student();
        student.setId(7L);
        student.setName("Ana Souza");
        student.setRegistrationNumber("2021001");
        student.setReliabilityRate(new BigDecimal("100.00"));

        equipment = new Equipment();
        equipment.setId(1L);
        equipment.setName("Osciloscópio");
        equipment.setQuantity(1);
        equipment.setCurrentStatus(EquipmentStatus.DISPONIVEL);
    }

    private LoanRequestDTO request(LoanItemRequestDTO... items) {
        return LoanRequestDTO.builder()
                .studentRegistrationNumber("2021001")
                .studentName("Ana Souza")
                .studentEmail("ana@email.com")
                .studentPhone("1199999999")
                .professorId(10L)
                .items(List.of(items))
                .build();
    }

    private LoanItemRequestDTO item(Long equipmentId) {
        return LoanItemRequestDTO.builder()
                .equipmentId(equipmentId)
                .checkoutPhoto("uploads/foto-" + equipmentId + ".jpg")
                .checkoutCondition("Sem avarias")
                .build();
    }

    private List<EquipmentUnit> buildUnits(Equipment ofEquipment, int count, EquipmentStatus status) {
        List<EquipmentUnit> units = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            EquipmentUnit unit = new EquipmentUnit();
            unit.setId((long) i);
            unit.setEquipment(ofEquipment);
            unit.setUnitNumber(i);
            unit.setStatus(status);
            units.add(unit);
        }
        return units;
    }

    private void stubHappyPath() {
        when(professorRepository.findById(10L)).thenReturn(Optional.of(professor));
        when(technicianRepository.findByLogin("tecnico.teste")).thenReturn(Optional.of(technician));
        when(equipmentRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(equipment));
        when(equipmentUnitRepository.findByEquipmentIdAndStatusForUpdate(eq(1L), eq(EquipmentStatus.DISPONIVEL)))
                .thenReturn(buildUnits(equipment, equipment.getQuantity(), EquipmentStatus.DISPONIVEL));
        lenient().when(equipmentUnitRepository.save(any(EquipmentUnit.class))).thenAnswer(inv -> inv.getArgument(0));
        when(studentService.findOrCreateByRegistrationNumber(any(), any(), any(), any())).thenReturn(student);
        lenient().when(loanRepository.hasOverdueLoan(eq(student), any(LocalDateTime.class))).thenReturn(false);
        lenient().when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> {
            Loan loan = inv.getArgument(0);
            loan.setId(100L);
            return loan;
        });
        lenient().when(loanItemRepository.save(any(LoanItem.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void createsLoanWithOneItemPerEquipmentAndClaimsAUnit() {
        stubHappyPath();

        LoanResponseDTO response = loanService.createLoan(request(item(1L)), "tecnico.teste");

        assertThat(response.getLoanId()).isEqualTo(100L);
        assertThat(response.getLoanStatus()).isEqualTo("in_progress");
        assertThat(response.getStudentId()).isEqualTo(7L);
        assertThat(response.getProfessorId()).isEqualTo(10L);
        assertThat(response.getItems()).hasSize(1);
        assertThat(response.getItems().get(0).getItemStatus()).isEqualTo("loaned");
        assertThat(response.getItems().get(0).getCheckoutPhoto()).isEqualTo("uploads/foto-1.jpg");

        // A unidade reservada vira EMPRESTADO, e o agregado do equipamento é recalculado
        // (a lógica do recálculo em si é testada em EquipmentServiceTest).
        ArgumentCaptor<EquipmentUnit> unitCaptor = ArgumentCaptor.forClass(EquipmentUnit.class);
        verify(equipmentUnitRepository).save(unitCaptor.capture());
        assertThat(unitCaptor.getValue().getStatus()).isEqualTo(EquipmentStatus.EMPRESTADO);
        verify(equipmentService).recomputeAggregateStatus(equipment);
    }

    @Test
    void defaultsExpectedReturnDateToSevenDaysWhenNotInformed() {
        stubHappyPath();

        LoanResponseDTO response = loanService.createLoan(request(item(1L)), "tecnico.teste");

        assertThat(response.getExpectedReturnDate())
                .isBetween(LocalDateTime.now().plusDays(7).minusMinutes(1),
                        LocalDateTime.now().plusDays(7).plusMinutes(1));
    }

    @Test
    void usesExpectedReturnDateWhenInformed() {
        stubHappyPath();
        LocalDateTime expected = LocalDateTime.now().plusDays(3);
        LoanRequestDTO request = request(item(1L));
        request.setExpectedReturnDate(expected);

        LoanResponseDTO response = loanService.createLoan(request, "tecnico.teste");

        assertThat(response.getExpectedReturnDate()).isEqualTo(expected);
    }

    @Test
    void claimsOnlyTheRequestedUnits_WhenEquipmentHasMoreFreeUnitsThanRequested() {
        equipment.setQuantity(3);
        stubHappyPath();

        loanService.createLoan(request(item(1L)), "tecnico.teste");

        // Só 1 das 3 unidades livres é reservada; as outras 2 continuam DISPONIVEL pra
        // outros empréstimos (ver EquipmentServiceTest pro recálculo do agregado).
        verify(equipmentUnitRepository, times(1)).save(any(EquipmentUnit.class));
    }

    @Test
    void rejectsLoanWhenEquipmentIsAlreadyLoaned() {
        equipment.setCurrentStatus(EquipmentStatus.EMPRESTADO);
        when(professorRepository.findById(10L)).thenReturn(Optional.of(professor));
        when(technicianRepository.findByLogin("tecnico.teste")).thenReturn(Optional.of(technician));
        when(equipmentRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(equipment));

        assertThatThrownBy(() -> loanService.createLoan(request(item(1L)), "tecnico.teste"))
                .isInstanceOf(EquipmentNotAvailableException.class);

        verify(loanRepository, never()).save(any());
        verify(studentService, never()).findOrCreateByRegistrationNumber(any(), any(), any(), any());
    }

    @Test
    void rejectsLoanWhenRequestedUnitsExceedAvailableUnits() {
        equipment.setQuantity(2);
        when(professorRepository.findById(10L)).thenReturn(Optional.of(professor));
        when(technicianRepository.findByLogin("tecnico.teste")).thenReturn(Optional.of(technician));
        when(equipmentRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(equipment));
        // Só 1 das 2 unidades está livre (a outra está emprestada, por isso não entra na lista).
        when(equipmentUnitRepository.findByEquipmentIdAndStatusForUpdate(1L, EquipmentStatus.DISPONIVEL))
                .thenReturn(buildUnits(equipment, 1, EquipmentStatus.DISPONIVEL));

        assertThatThrownBy(() -> loanService.createLoan(request(item(1L), item(1L)), "tecnico.teste"))
                .isInstanceOf(EquipmentNotAvailableException.class)
                .hasMessageContaining("apenas 1");

        verify(loanRepository, never()).save(any());
    }

    @Test
    void rejectsLoanWhenEquipmentDoesNotExist() {
        when(professorRepository.findById(10L)).thenReturn(Optional.of(professor));
        when(technicianRepository.findByLogin("tecnico.teste")).thenReturn(Optional.of(technician));
        when(equipmentRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of());

        assertThatThrownBy(() -> loanService.createLoan(request(item(1L)), "tecnico.teste"))
                .isInstanceOf(EquipmentNotFoundException.class);
    }

    @Test
    void rejectsLoanWhenProfessorDoesNotExist() {
        when(professorRepository.findById(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> loanService.createLoan(request(item(1L)), "tecnico.teste"))
                .isInstanceOf(ProfessorNotFoundException.class);

        verify(loanRepository, never()).save(any());
    }

    @Test
    void rejectsLoanWhenStudentHasOverdueLoan() {
        stubHappyPath();
        when(loanRepository.hasOverdueLoan(eq(student), any(LocalDateTime.class))).thenReturn(true);

        assertThatThrownBy(() -> loanService.createLoan(request(item(1L)), "tecnico.teste"))
                .isInstanceOf(LoanNotAllowedException.class)
                .hasMessageContaining("atraso");

        verify(loanRepository, never()).save(any());
        // O bloqueio do aluno acontece depois de reservar as unidades (ver claimUnits), mas
        // antes de de fato marcá-las como emprestadas — nenhuma unidade deve ser alterada.
        verify(equipmentUnitRepository, never()).save(any());
        verify(equipmentService, never()).recomputeAggregateStatus(any());
    }

    @Test
    void rejectsLoanWhenStudentReliabilityIsBelowFiftyPercent() {
        student.setReliabilityRate(new BigDecimal("49.99"));
        stubHappyPath();

        assertThatThrownBy(() -> loanService.createLoan(request(item(1L)), "tecnico.teste"))
                .isInstanceOf(LoanNotAllowedException.class)
                .hasMessageContaining("confiabilidade");

        verify(loanRepository, never()).save(any());
    }

    @Test
    void allowsLoanWhenStudentReliabilityIsExactlyFiftyPercent() {
        student.setReliabilityRate(new BigDecimal("50.00"));
        stubHappyPath();

        LoanResponseDTO response = loanService.createLoan(request(item(1L)), "tecnico.teste");

        assertThat(response.getLoanId()).isEqualTo(100L);
    }

    @Test
    void listsActiveLoansWithEquipmentNameAndQuantityFromLoanedItems() {
        Loan loan = new Loan();
        loan.setId(200L);
        loan.setStudent(student);
        loan.setResponsibleProfessor(professor);
        loan.setTechnician(technician);
        loan.setCheckoutDate(LocalDateTime.now().minusDays(1));
        loan.setExpectedReturnDate(LocalDateTime.now().plusDays(6));
        loan.setLoanStatus("in_progress");

        LoanItem loanedItem = new LoanItem();
        loanedItem.setEquipment(equipment);
        loanedItem.setItemStatus("loaned");

        LoanItem returnedItem = new LoanItem();
        returnedItem.setEquipment(equipment);
        returnedItem.setItemStatus("returned");

        loan.setLoanItems(List.of(loanedItem, returnedItem));

        when(loanRepository.findAllActiveOrderByCheckoutDateDesc()).thenReturn(List.of(loan));

        List<LoanSummaryDTO> result = loanService.findAllActiveLoans();

        assertThat(result).hasSize(1);
        LoanSummaryDTO summary = result.get(0);
        assertThat(summary.getLoanId()).isEqualTo(200L);
        assertThat(summary.getEquipmentId()).isEqualTo(1L);
        assertThat(summary.getEquipmentName()).isEqualTo("Osciloscópio");
        assertThat(summary.getQuantity()).isEqualTo(1);
        assertThat(summary.getStudentName()).isEqualTo("Ana Souza");
        assertThat(summary.getStudentRegistrationNumber()).isEqualTo("2021001");
        assertThat(summary.getProfessorId()).isEqualTo(10L);
        assertThat(summary.getProfessorName()).isEqualTo("Carlos Lima");
        assertThat(summary.getTechnicianName()).isEqualTo("Técnico");
        assertThat(summary.getLoanStatus()).isEqualTo("in_progress");
    }

    @Test
    void listsActiveLoanWithNullEquipmentNameWhenAllItemsAlreadyReturned() {
        Loan loan = new Loan();
        loan.setId(201L);
        loan.setStudent(student);
        loan.setResponsibleProfessor(professor);
        loan.setTechnician(technician);
        loan.setCheckoutDate(LocalDateTime.now());
        loan.setExpectedReturnDate(LocalDateTime.now().plusDays(7));
        loan.setLoanStatus("partial");

        LoanItem returnedItem = new LoanItem();
        returnedItem.setEquipment(equipment);
        returnedItem.setItemStatus("returned");
        loan.setLoanItems(List.of(returnedItem));

        when(loanRepository.findAllActiveOrderByCheckoutDateDesc()).thenReturn(List.of(loan));

        List<LoanSummaryDTO> result = loanService.findAllActiveLoans();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getEquipmentId()).isNull();
        assertThat(result.get(0).getEquipmentName()).isNull();
        assertThat(result.get(0).getQuantity()).isZero();
    }

    @Test
    void returnsEmptyListWhenThereAreNoActiveLoans() {
        when(loanRepository.findAllActiveOrderByCheckoutDateDesc()).thenReturn(List.of());

        List<LoanSummaryDTO> result = loanService.findAllActiveLoans();

        assertThat(result).isEmpty();
    }

    @Test
    void listsOverdueLoansWithDaysOverdueAndStudentContact() {
        student.setEmail("ana@email.com");
        student.setPhone("11999999999");

        Loan loan = new Loan();
        loan.setId(300L);
        loan.setStudent(student);
        loan.setResponsibleProfessor(professor);
        loan.setTechnician(technician);
        loan.setCheckoutDate(LocalDateTime.now().minusDays(10));
        loan.setExpectedReturnDate(LocalDateTime.now().minusDays(5).minusHours(1));
        loan.setExtendedDate(LocalDateTime.now().minusDays(3).minusHours(1));
        loan.setLoanStatus("late");

        LoanItem loanedItem = new LoanItem();
        loanedItem.setEquipment(equipment);
        loanedItem.setItemStatus("loaned");
        loan.setLoanItems(List.of(loanedItem));

        when(loanRepository.findOverdueLoans(any(LocalDateTime.class))).thenReturn(List.of(loan));

        List<OverdueLoanDTO> result = loanService.findOverdueLoans();

        assertThat(result).hasSize(1);
        OverdueLoanDTO overdue = result.get(0);
        assertThat(overdue.getLoanId()).isEqualTo(300L);
        assertThat(overdue.getEquipmentName()).isEqualTo("Osciloscópio");
        assertThat(overdue.getQuantity()).isEqualTo(1);
        assertThat(overdue.getStudentEmail()).isEqualTo("ana@email.com");
        assertThat(overdue.getStudentPhone()).isEqualTo("11999999999");
        assertThat(overdue.getProfessorName()).isEqualTo("Carlos Lima");
        // O prazo vigente é o prorrogado, não o original.
        assertThat(overdue.getDueDate()).isEqualTo(loan.getExtendedDate());
        assertThat(overdue.getDaysOverdue()).isEqualTo(3);
    }

    @Test
    void returnsEmptyListWhenThereAreNoOverdueLoans() {
        when(loanRepository.findOverdueLoans(any(LocalDateTime.class))).thenReturn(List.of());

        assertThat(loanService.findOverdueLoans()).isEmpty();
    }

    @Test
    void marksOverdueLoansUsingCurrentTime() {
        when(loanRepository.markOverdueLoans(any(LocalDateTime.class))).thenReturn(2);

        int updated = loanService.markOverdueLoans();

        assertThat(updated).isEqualTo(2);
    }

    // --- devolução (RF04): status do equipamento ---

    private Loan loanWithLoanedItems(int loanedItemsInThisLoan) {
        Loan loan = new Loan();
        loan.setId(100L);
        loan.setLoanStatus("in_progress");
        loan.setExpectedReturnDate(LocalDateTime.now().plusDays(3));
        List<LoanItem> items = new java.util.ArrayList<>();
        for (int i = 0; i < loanedItemsInThisLoan; i++) {
            LoanItem loanItem = new LoanItem();
            loanItem.setId(200L + i);
            loanItem.setLoan(loan);
            loanItem.setEquipment(equipment);
            loanItem.setItemStatus("loaned");
            items.add(loanItem);
        }
        loan.setLoanItems(items);
        when(loanRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(loan));
        lenient().when(loanItemRepository.findByLoanIdAndItemStatusOrderById(100L, "loaned")).thenReturn(items);
        lenient().when(technicianRepository.findByLogin("tecnico.teste")).thenReturn(Optional.of(technician));
        lenient().when(loanItemRepository.save(any(LoanItem.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(loanReturnRepository.save(any(LoanReturn.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));
        return loan;
    }

    private LoanReturnRequestDTO returnRequest(int quantity) {
        return LoanReturnRequestDTO.builder()
                .quantity(quantity)
                .returnCondition("Sem avarias")
                .returnPhoto("uploads/devolucao.jpg")
                .verificationStatus("Funcionando normalmente")
                .build();
    }

    @Test
    void releasesTheReturnedUnitAndRecomputesTheAggregate() {
        // Arrange: empréstimo de 1 unidade específica, vinculada ao LoanItem (fluxo normal,
        // pós-V10) — devolver o item deve devolver exatamente essa unidade para DISPONIVEL.
        equipment.setQuantity(1);
        Loan loan = loanWithLoanedItems(1);
        EquipmentUnit unit = buildUnits(equipment, 1, EquipmentStatus.EMPRESTADO).get(0);
        loan.getLoanItems().get(0).setUnit(unit);

        loanService.registerReturn(100L, returnRequest(1), "tecnico.teste");

        assertThat(unit.getStatus()).isEqualTo(EquipmentStatus.DISPONIVEL);
        verify(equipmentUnitRepository).save(unit);
        verify(equipmentService).recomputeAggregateStatus(equipment);
    }

    @Test
    void stillRecomputesTheAggregate_ForLoanItemsWithoutAUnit() {
        // Arrange: LoanItem de um empréstimo anterior à V10 (unidades por equipamento), sem
        // unidade vinculada — a devolução não tem unidade pra liberar, mas ainda recalcula o
        // agregado do equipamento (ele pode ter ganhado unidades novas desde então).
        equipment.setQuantity(3);
        equipment.setCurrentStatus(EquipmentStatus.MANUTENCAO);
        loanWithLoanedItems(1);

        loanService.registerReturn(100L, returnRequest(1), "tecnico.teste");

        verify(equipmentUnitRepository, never()).save(any());
        verify(equipmentService).recomputeAggregateStatus(equipment);
    }

    @Test
    void partialReturnLeavesLoanAsPartial() {
        equipment.setQuantity(3);
        Loan loan = loanWithLoanedItems(3);

        var response = loanService.registerReturn(100L, returnRequest(1), "tecnico.teste");

        assertThat(loan.getLoanStatus()).isEqualTo("partial");
        assertThat(response.getLoanStatus()).isEqualTo("partial");
        assertThat(response.getRemainingQuantity()).isEqualTo(2);
        assertThat(response.getReturnedLoanItemIds()).containsExactly(200L);
    }

    @Test
    void fullReturnLeavesLoanAsReturned() {
        equipment.setQuantity(2);
        Loan loan = loanWithLoanedItems(2);

        var response = loanService.registerReturn(100L, returnRequest(2), "tecnico.teste");

        assertThat(loan.getLoanStatus()).isEqualTo("returned");
        assertThat(response.getRemainingQuantity()).isZero();
        verify(loanReturnRepository, times(2)).save(any(LoanReturn.class));
        // 1 chamada só: as 2 unidades devolvidas são do mesmo equipamento.
        verify(equipmentService, times(1)).recomputeAggregateStatus(equipment);
    }

    @Test
    void returnWithQuantityGreaterThanLoanedIsRejected() {
        loanWithLoanedItems(2);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> loanService.registerReturn(100L, returnRequest(3), "tecnico.teste"))
                .isInstanceOf(com.labtrack.labtrack.exception.LoanReturnNotAllowedException.class);
        verify(loanReturnRepository, never()).save(any());
    }

    @Test
    void returnOfAlreadyReturnedLoanIsRejected() {
        Loan loan = loanWithLoanedItems(1);
        loan.setLoanStatus("returned");

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> loanService.registerReturn(100L, returnRequest(1), "tecnico.teste"))
                .isInstanceOf(com.labtrack.labtrack.exception.LoanReturnNotAllowedException.class);
        verify(loanReturnRepository, never()).save(any());
    }

    // --- edição de empréstimo em andamento (tela 17) ---

    private LoanUpdateRequestDTO updateRequest(Long professorId, LocalDateTime expectedReturnDate, String notes) {
        return LoanUpdateRequestDTO.builder()
                .professorId(professorId)
                .expectedReturnDate(expectedReturnDate)
                .notes(notes)
                .build();
    }

    @Test
    void updateLoanExtendsDueDateChangesProfessorAndSetsNotes() {
        Loan loan = loanWithLoanedItems(1);
        Professor newProfessor = new Professor();
        newProfessor.setId(20L);
        newProfessor.setName("Profa. Ana");
        when(professorRepository.findById(20L)).thenReturn(Optional.of(newProfessor));
        LocalDateTime newDueDate = LocalDateTime.now().plusDays(10);

        var response = loanService.updateLoan(100L, updateRequest(20L, newDueDate, "Prorrogado a pedido"));

        assertThat(loan.getResponsibleProfessor()).isEqualTo(newProfessor);
        assertThat(loan.getExtendedDate()).isEqualTo(newDueDate);
        assertThat(loan.getNotes()).isEqualTo("Prorrogado a pedido");
        assertThat(response.getProfessorId()).isEqualTo(20L);
        assertThat(response.getProfessorName()).isEqualTo("Profa. Ana");
        assertThat(response.getExpectedReturnDate()).isEqualTo(newDueDate);
        assertThat(response.getNotes()).isEqualTo("Prorrogado a pedido");
    }

    @Test
    void updateLoanDoesNotChangeOriginalExpectedReturnDate() {
        Loan loan = loanWithLoanedItems(1);
        LocalDateTime originalDueDate = loan.getExpectedReturnDate();
        when(professorRepository.findById(10L)).thenReturn(Optional.of(professor));

        loanService.updateLoan(100L, updateRequest(10L, LocalDateTime.now().plusDays(5), null));

        assertThat(loan.getExpectedReturnDate()).isEqualTo(originalDueDate);
    }

    @Test
    void updateOfUnknownLoanIsRejected() {
        when(loanRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> loanService.updateLoan(999L, updateRequest(10L, LocalDateTime.now().plusDays(5), null)))
                .isInstanceOf(LoanNotFoundException.class);
    }

    @Test
    void updateWithUnknownProfessorIsRejected() {
        loanWithLoanedItems(1);
        when(professorRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> loanService.updateLoan(100L, updateRequest(999L, LocalDateTime.now().plusDays(5), null)))
                .isInstanceOf(ProfessorNotFoundException.class);
    }

    @Test
    void updateOfAlreadyReturnedLoanIsRejected() {
        Loan loan = loanWithLoanedItems(1);
        loan.setLoanStatus("returned");

        assertThatThrownBy(
                () -> loanService.updateLoan(100L, updateRequest(10L, LocalDateTime.now().plusDays(5), null)))
                .isInstanceOf(LoanUpdateNotAllowedException.class);
        verify(loanRepository, never()).save(loan);
    }
}
