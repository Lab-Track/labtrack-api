package com.labtrack.labtrack.service;

import com.labtrack.labtrack.dto.ActiveLoanItemDTO;
import com.labtrack.labtrack.dto.LoanItemRequestDTO;
import com.labtrack.labtrack.dto.LoanRequestDTO;
import com.labtrack.labtrack.dto.LoanResponseDTO;
import com.labtrack.labtrack.dto.LoanReturnRequestDTO;
import com.labtrack.labtrack.dto.LoanReturnResponseDTO;
import com.labtrack.labtrack.dto.LoanSummaryDTO;
import com.labtrack.labtrack.dto.LoanUpdateRequestDTO;
import com.labtrack.labtrack.dto.LoanUpdateResponseDTO;
import com.labtrack.labtrack.dto.OverdueLoanDTO;
import com.labtrack.labtrack.exception.EquipmentNotAvailableException;
import com.labtrack.labtrack.exception.EquipmentNotFoundException;
import com.labtrack.labtrack.exception.LoanNotAllowedException;
import com.labtrack.labtrack.exception.LoanNotFoundException;
import com.labtrack.labtrack.exception.LoanReturnNotAllowedException;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class LoanService {

    static final String LOAN_STATUS_IN_PROGRESS = "in_progress";
    static final String LOAN_STATUS_PARTIAL = "partial";
    static final String LOAN_STATUS_RETURNED = "returned";
    static final String LOAN_STATUS_LATE = "late";
    static final String ITEM_STATUS_LOANED = "loaned";
    static final String ITEM_STATUS_RETURNED = "returned";
    static final int DEFAULT_LOAN_DAYS = 7;
    // RN07: aluno com confiabilidade abaixo de 50% não pode pegar equipamento emprestado.
    static final BigDecimal MIN_RELIABILITY_RATE = BigDecimal.valueOf(50);

    private final LoanRepository loanRepository;
    private final LoanItemRepository loanItemRepository;
    private final LoanReturnRepository loanReturnRepository;
    private final EquipmentRepository equipmentRepository;
    private final EquipmentUnitRepository equipmentUnitRepository;
    private final EquipmentService equipmentService;
    private final ProfessorRepository professorRepository;
    private final TechnicianRepository technicianRepository;
    private final StudentService studentService;

    /**
     * Registra um empréstimo (RF02, RF11, RF12, RF16, RN01, RN04, RN05, RN07) numa única transação:
     * reserva unidades DISPONIVEL específicas por equipamento (RN01) antes de tocar no aluno,
     * cadastra/recupera o aluno pela matrícula, aplica os bloqueios do aluno (RN05, RN07), grava
     * 1 Loan + 1 LoanItem por unidade reservada (cada LoanItem fica ligado à sua EquipmentUnit,
     * que vira EMPRESTADO) e recalcula o status agregado de cada equipamento envolvido. A RN04
     * (foto obrigatória) é validada no DTO.
     */
    @Transactional
    public LoanResponseDTO createLoan(LoanRequestDTO request, String technicianLogin) {
        log.info("Registrando empréstimo: professor={}, itens={}", request.getProfessorId(),
                request.getItems().size());

        Professor professor = professorRepository.findById(request.getProfessorId())
                .orElseThrow(() -> new ProfessorNotFoundException(request.getProfessorId()));

        Technician technician = technicianRepository.findByLogin(technicianLogin)
                .orElseThrow(() -> new IllegalStateException(
                        "Técnico autenticado não encontrado: " + technicianLogin));

        Map<Long, Long> requestedUnits = request.getItems().stream()
                .collect(Collectors.groupingBy(LoanItemRequestDTO::getEquipmentId,
                        LinkedHashMap::new, Collectors.counting()));

        Map<Long, Equipment> equipments = equipmentRepository.findAllByIdForUpdate(requestedUnits.keySet())
                .stream()
                .collect(Collectors.toMap(Equipment::getId, Function.identity()));

        // Reserva N unidades DISPONIVEL específicas por equipamento solicitado — cada unidade
        // reservada aqui vira EMPRESTADO, e só ela (não as demais unidades do mesmo equipamento)
        // fica indisponível pra outros empréstimos.
        Map<Long, List<EquipmentUnit>> claimedUnits = new LinkedHashMap<>();
        for (Map.Entry<Long, Long> requested : requestedUnits.entrySet()) {
            Equipment equipment = equipments.get(requested.getKey());
            if (equipment == null) {
                throw new EquipmentNotFoundException(requested.getKey());
            }
            claimedUnits.put(equipment.getId(), claimUnits(equipment, requested.getValue()));
        }

        Student student = studentService.findOrCreateByRegistrationNumber(
                request.getStudentRegistrationNumber(), request.getStudentName(),
                request.getStudentEmail(), request.getStudentPhone());

        LocalDateTime now = LocalDateTime.now();
        ensureStudentCanBorrow(student, now);

        Loan loan = new Loan();
        loan.setStudent(student);
        loan.setResponsibleProfessor(professor);
        loan.setTechnician(technician);
        loan.setCheckoutDate(now);
        loan.setExpectedReturnDate(request.getExpectedReturnDate() != null
                ? request.getExpectedReturnDate()
                : now.plusDays(DEFAULT_LOAN_DAYS));
        loan.setLoanStatus(LOAN_STATUS_IN_PROGRESS);
        Loan savedLoan = loanRepository.save(loan);

        Map<Long, Integer> nextUnitIndex = new LinkedHashMap<>();
        List<LoanItem> items = new ArrayList<>();
        for (LoanItemRequestDTO itemRequest : request.getItems()) {
            Long equipmentId = itemRequest.getEquipmentId();
            int index = nextUnitIndex.merge(equipmentId, 1, Integer::sum) - 1;
            EquipmentUnit unit = claimedUnits.get(equipmentId).get(index);
            unit.setStatus(EquipmentStatus.EMPRESTADO);
            equipmentUnitRepository.save(unit);

            LoanItem item = new LoanItem();
            item.setLoan(savedLoan);
            item.setEquipment(equipments.get(equipmentId));
            item.setUnit(unit);
            item.setCheckoutPhoto(itemRequest.getCheckoutPhoto());
            item.setCheckoutCondition(itemRequest.getCheckoutCondition());
            item.setItemStatus(ITEM_STATUS_LOANED);
            items.add(loanItemRepository.save(item));
        }

        equipments.values().forEach(equipmentService::recomputeAggregateStatus);

        log.info("Empréstimo {} registrado para o aluno {}", savedLoan.getId(), student.getId());

        return toResponse(savedLoan, student, professor, items);
    }

    /**
     * Lista os empréstimos ainda não devolvidos (RF03), mais recentes primeiro, para a tela de
     * acompanhamento de empréstimos do técnico.
     */
    @Transactional(readOnly = true)
    public List<LoanSummaryDTO> findAllActiveLoans() {
        log.info("Buscando todos os empréstimos em andamento");

        List<LoanSummaryDTO> loans = loanRepository.findAllActiveOrderByCheckoutDateDesc().stream()
                .map(this::toSummary)
                .toList();

        log.info("Retornando {} empréstimo(s) em andamento", loans.size());
        return loans;
    }

    /**
     * Lista os empréstimos em atraso (RF10), do prazo mais antigo para o mais recente, com o contato do
     * aluno para o alerta. Não depende do job de atraso já ter rodado (ver LoanRepository.findOverdueLoans).
     */
    @Transactional(readOnly = true)
    public List<OverdueLoanDTO> findOverdueLoans() {
        log.info("Buscando empréstimos em atraso");

        LocalDateTime now = LocalDateTime.now();
        List<OverdueLoanDTO> loans = loanRepository.findOverdueLoans(now).stream()
                .map(loan -> toOverdue(loan, now))
                .toList();

        log.info("Retornando {} empréstimo(s) em atraso", loans.size());
        return loans;
    }

    /**
     * Persiste o atraso: empréstimos abertos com prazo vencido viram 'late'. Chamado pelo job agendado;
     * a RN05 não depende dele (ver LoanRepository.hasOverdueLoan).
     */
    @Transactional
    public int markOverdueLoans() {
        int updated = loanRepository.markOverdueLoans(LocalDateTime.now());
        if (updated > 0) {
            log.info("{} empréstimo(s) marcado(s) como atrasado(s)", updated);
        }
        return updated;
    }

    /**
     * Registra a devolução de uma ou mais unidades de um empréstimo (RF04). Devolve as unidades
     * mais antigas ainda emprestadas (loan_item com item_status='loaned'), grava 1 LoanReturn por
     * unidade devolvida, atualiza o status do empréstimo (partial/returned) e libera cada
     * EquipmentUnit devolvida de volta para DISPONIVEL, recalculando o status agregado do(s)
     * equipamento(s) envolvido(s).
     */
    @Transactional
    public LoanReturnResponseDTO registerReturn(
            Long loanId, LoanReturnRequestDTO request, String technicianLogin) {
        log.info("Registrando devolução do empréstimo {}: quantidade={}", loanId, request.getQuantity());

        Loan loan = loanRepository.findByIdForUpdate(loanId)
                .orElseThrow(() -> new LoanNotFoundException(loanId));

        if (LOAN_STATUS_RETURNED.equals(loan.getLoanStatus())) {
            throw new LoanReturnNotAllowedException(
                    "Empréstimo " + loanId + " já foi totalmente devolvido");
        }

        List<LoanItem> loanedItems =
                loanItemRepository.findByLoanIdAndItemStatusOrderById(loanId, ITEM_STATUS_LOANED);
        if (request.getQuantity() > loanedItems.size()) {
            throw new LoanReturnNotAllowedException(
                    "Empréstimo " + loanId + " tem apenas " + loanedItems.size()
                            + " unidade(s) emprestada(s), foram informadas " + request.getQuantity()
                            + " para devolução");
        }

        Technician technician = technicianRepository.findByLogin(technicianLogin)
                .orElseThrow(() -> new IllegalStateException(
                        "Técnico autenticado não encontrado: " + technicianLogin));

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime dueDate = loan.getExtendedDate() != null
                ? loan.getExtendedDate() : loan.getExpectedReturnDate();
        boolean overdue = now.isAfter(dueDate);

        List<LoanItem> itemsToReturn = loanedItems.subList(0, request.getQuantity());
        List<Long> returnedLoanItemIds = new ArrayList<>();
        Set<Equipment> equipmentsToRecompute = new LinkedHashSet<>();
        for (LoanItem item : itemsToReturn) {
            item.setItemStatus(ITEM_STATUS_RETURNED);
            loanItemRepository.save(item);

            // unit pode ser null pra empréstimos criados antes da V10 (unidades por equipamento);
            // nesse caso não há unidade pra liberar, só o LoanItem some do histórico de emprestadas.
            EquipmentUnit unit = item.getUnit();
            if (unit != null) {
                unit.setStatus(EquipmentStatus.DISPONIVEL);
                equipmentUnitRepository.save(unit);
            }
            equipmentsToRecompute.add(item.getEquipment());

            LoanReturn loanReturn = new LoanReturn();
            loanReturn.setLoanItem(item);
            loanReturn.setReturnDate(now);
            loanReturn.setReturnCondition(request.getReturnCondition());
            loanReturn.setReturnPhoto(request.getReturnPhoto());
            loanReturn.setNotes(request.getNotes());
            loanReturn.setVerificationStatus(request.getVerificationStatus());
            loanReturn.setOverdue(overdue);
            loanReturnRepository.save(loanReturn);

            returnedLoanItemIds.add(item.getId());
        }

        int remaining = loanedItems.size() - itemsToReturn.size();
        loan.setLoanStatus(remaining == 0 ? LOAN_STATUS_RETURNED : LOAN_STATUS_PARTIAL);
        loanRepository.save(loan);

        equipmentsToRecompute.forEach(equipmentService::recomputeAggregateStatus);

        // RN07: devolução em atraso reduz a confiabilidade do aluno (a taxa só reflete atrasos já
        // concluídos; um empréstimo apenas "atrasado" e ainda não devolvido não penaliza por si só).
        if (overdue) {
            studentService.applyLateReturnPenalty(loan.getStudent().getId());
        }

        log.info("Devolução registrada: empréstimo {} agora '{}' ({} unidade(s) ainda emprestada(s))",
                loanId, loan.getLoanStatus(), remaining);

        return LoanReturnResponseDTO.builder()
                .loanId(loanId)
                .loanStatus(loan.getLoanStatus())
                .remainingQuantity(remaining)
                .returnedLoanItemIds(returnedLoanItemIds)
                .returnDate(now)
                .overdue(overdue)
                .build();
    }

    /**
     * Edita um empréstimo em andamento (tela 17): prorroga a previsão de devolução (gravada em
     * extended_date, sem sobrescrever a data original do empréstimo), troca o professor
     * responsável e atualiza as observações. Não mexe em equipamento, aluno ou quantidade, e não
     * é permitido depois que o empréstimo já foi totalmente devolvido.
     */
    @Transactional
    public LoanUpdateResponseDTO updateLoan(Long loanId, LoanUpdateRequestDTO request) {
        log.info("Editando empréstimo {}: professor={}", loanId, request.getProfessorId());

        Loan loan = loanRepository.findByIdForUpdate(loanId)
                .orElseThrow(() -> new LoanNotFoundException(loanId));

        if (LOAN_STATUS_RETURNED.equals(loan.getLoanStatus())) {
            throw new LoanUpdateNotAllowedException(
                    "Empréstimo " + loanId + " já foi devolvido e não pode mais ser editado");
        }

        Professor professor = professorRepository.findById(request.getProfessorId())
                .orElseThrow(() -> new ProfessorNotFoundException(request.getProfessorId()));

        loan.setResponsibleProfessor(professor);
        loan.setExtendedDate(request.getExpectedReturnDate());
        loan.setNotes(request.getNotes());

        // A prorrogação sempre grava uma previsão futura (@Future no DTO), então um empréstimo que
        // estava 'late' deixa de estar atrasado; sem isso o status 'late' persistido pelo job
        // (LoanOverdueScheduler) nunca seria revertido e a tela continuaria mostrando "Atrasado".
        if (LOAN_STATUS_LATE.equals(loan.getLoanStatus())) {
            boolean hasReturnedItems =
                    loanItemRepository.existsByLoanIdAndItemStatus(loanId, ITEM_STATUS_RETURNED);
            loan.setLoanStatus(hasReturnedItems ? LOAN_STATUS_PARTIAL : LOAN_STATUS_IN_PROGRESS);
        }

        Loan saved = loanRepository.save(loan);

        log.info("Empréstimo {} atualizado: professor={}, previsão de devolução={}",
                loanId, professor.getId(), request.getExpectedReturnDate());

        return LoanUpdateResponseDTO.builder()
                .loanId(saved.getId())
                .professorId(professor.getId())
                .professorName(professor.getName())
                .expectedReturnDate(saved.getExtendedDate())
                .notes(saved.getNotes())
                .loanStatus(saved.getLoanStatus())
                .build();
    }

    // RN01: só empresta equipamento com pelo menos 1 unidade DISPONIVEL, e reserva (trava) as N
    // unidades DISPONIVEL de menor unit_number — cada equipamento tem sua própria disponibilidade,
    // independente do status de outras unidades do mesmo tipo (ex.: 1 de 2 em manutenção não
    // bloqueia a outra).
    private List<EquipmentUnit> claimUnits(Equipment equipment, long requestedUnits) {
        if (equipment.getCurrentStatus() != EquipmentStatus.DISPONIVEL) {
            throw new EquipmentNotAvailableException(
                    "Equipamento " + equipment.getId() + " indisponível para empréstimo (status "
                            + equipment.getCurrentStatus() + ")");
        }

        List<EquipmentUnit> available = equipmentUnitRepository
                .findByEquipmentIdAndStatusForUpdate(equipment.getId(), EquipmentStatus.DISPONIVEL);
        if (requestedUnits > available.size()) {
            throw new EquipmentNotAvailableException(
                    "Equipamento " + equipment.getId() + " tem apenas " + available.size()
                            + " unidade(s) disponível(is), foram solicitadas " + requestedUnits);
        }
        return available.subList(0, (int) requestedUnits);
    }

    private void ensureStudentCanBorrow(Student student, LocalDateTime now) {
        if (loanRepository.hasOverdueLoan(student, now)) {
            throw new LoanNotAllowedException(
                    "Aluno possui empréstimo em atraso e não pode realizar novo empréstimo");
        }
        if (student.getReliabilityRate().compareTo(MIN_RELIABILITY_RATE) < 0) {
            throw new LoanNotAllowedException(
                    "Aluno com confiabilidade abaixo de 50% não pode realizar novo empréstimo");
        }
    }

    // Empréstimos com vários tipos de equipamento ainda não existem (RF09, previsto para um encontro
    // futuro); até lá cada empréstimo tem um único equipamento, repetido por unidade retirada.
    private LoanSummaryDTO toSummary(Loan loan) {
        List<LoanItem> activeItems = loan.getLoanItems().stream()
                .filter(item -> ITEM_STATUS_LOANED.equals(item.getItemStatus()))
                .toList();
        Equipment equipment = activeItems.isEmpty() ? null : activeItems.get(0).getEquipment();

        return LoanSummaryDTO.builder()
                .loanId(loan.getId())
                .equipmentId(equipment != null ? equipment.getId() : null)
                .equipmentName(equipment != null ? equipment.getName() : null)
                .quantity(activeItems.size())
                .studentName(loan.getStudent().getName())
                .studentRegistrationNumber(loan.getStudent().getRegistrationNumber())
                .professorId(loan.getResponsibleProfessor().getId())
                .professorName(loan.getResponsibleProfessor().getName())
                .technicianName(loan.getTechnician().getName())
                .checkoutDate(loan.getCheckoutDate())
                .expectedReturnDate(loan.getExtendedDate() != null
                        ? loan.getExtendedDate() : loan.getExpectedReturnDate())
                .loanStatus(loan.getLoanStatus())
                .notes(loan.getNotes())
                .build();
    }

    private OverdueLoanDTO toOverdue(Loan loan, LocalDateTime now) {
        List<LoanItem> items = loan.getLoanItems() != null ? loan.getLoanItems() : List.of();
        List<LoanItem> activeItems = items.stream()
                .filter(item -> ITEM_STATUS_LOANED.equals(item.getItemStatus()))
                .toList();
        Equipment equipment = activeItems.isEmpty() ? null : activeItems.get(0).getEquipment();
        LocalDateTime dueDate = loan.getExtendedDate() != null
                ? loan.getExtendedDate() : loan.getExpectedReturnDate();
        Student student = loan.getStudent();

        return OverdueLoanDTO.builder()
                .loanId(loan.getId())
                .equipmentId(equipment != null ? equipment.getId() : null)
                .equipmentName(equipment != null ? equipment.getName() : null)
                .quantity(activeItems.size())
                .studentName(student.getName())
                .studentRegistrationNumber(student.getRegistrationNumber())
                .studentEmail(student.getEmail())
                .studentPhone(student.getPhone())
                .professorName(loan.getResponsibleProfessor().getName())
                .checkoutDate(loan.getCheckoutDate())
                .dueDate(dueDate)
                .daysOverdue(Math.max(0, Duration.between(dueDate, now).toDays()))
                .build();
    }

    private LoanResponseDTO toResponse(Loan loan, Student student, Professor professor, List<LoanItem> items) {
        return LoanResponseDTO.builder()
                .loanId(loan.getId())
                .studentId(student.getId())
                .studentName(student.getName())
                .studentRegistrationNumber(student.getRegistrationNumber())
                .professorId(professor.getId())
                .professorName(professor.getName())
                .checkoutDate(loan.getCheckoutDate())
                .expectedReturnDate(loan.getExpectedReturnDate())
                .loanStatus(loan.getLoanStatus())
                .items(items.stream()
                        .map(item -> ActiveLoanItemDTO.builder()
                                .loanItemId(item.getId())
                                .equipmentId(item.getEquipment().getId())
                                .equipmentName(item.getEquipment().getName())
                                .checkoutPhoto(item.getCheckoutPhoto())
                                .checkoutCondition(item.getCheckoutCondition())
                                .itemStatus(item.getItemStatus())
                                .build())
                        .toList())
                .build();
    }
}
