package com.labtrack.labtrack.service;

import com.labtrack.labtrack.dto.ActiveLoanDTO;
import com.labtrack.labtrack.dto.ActiveLoanItemDTO;
import com.labtrack.labtrack.dto.StudentCreateRequest;
import com.labtrack.labtrack.dto.StudentLoanHistoryDTO;
import com.labtrack.labtrack.dto.StudentResponse;
import com.labtrack.labtrack.dto.StudentSummaryDTO;
import com.labtrack.labtrack.exception.DuplicateRegistrationNumberException;
import com.labtrack.labtrack.exception.StudentDeletionNotAllowedException;
import com.labtrack.labtrack.exception.StudentNotFoundException;
import com.labtrack.labtrack.model.Equipment;
import com.labtrack.labtrack.model.Loan;
import com.labtrack.labtrack.model.LoanItem;
import com.labtrack.labtrack.model.LoanReturn;
import com.labtrack.labtrack.model.Student;
import com.labtrack.labtrack.repository.LoanItemRepository;
import com.labtrack.labtrack.repository.LoanRepository;
import com.labtrack.labtrack.repository.LoanReturnRepository;
import com.labtrack.labtrack.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class StudentService {

    private static final String EVENT_TYPE_CHECKOUT = "RETIRADA";
    private static final String EVENT_TYPE_RETURN = "DEVOLUCAO";
    // Penalidade aplicada a cada devolução feita em atraso; a taxa nunca fica negativa.
    private static final BigDecimal LATE_RETURN_RELIABILITY_PENALTY = BigDecimal.valueOf(10);

    private final StudentRepository studentRepository;
    private final LoanRepository loanRepository;
    private final LoanItemRepository loanItemRepository;
    private final LoanReturnRepository loanReturnRepository;

    @Transactional(readOnly = true)
    public List<ActiveLoanDTO> findActiveLoansByRegistration(String registration) {
        log.info("Buscando empréstimos ativos para matrícula: {}", registration);

        Student student = studentRepository.findByRegistrationNumber(registration)
                .orElseThrow(() -> new StudentNotFoundException(registration));

        List<Loan> activeLoans = loanRepository.findActiveLoansByStudent(student);

        log.info("Encontrados {} empréstimos ativos para matrícula: {}", activeLoans.size(), registration);

        return activeLoans.stream()
                .map(this::convertToDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<StudentSummaryDTO> findAll(String search, Pageable pageable) {
        log.info("Listando alunos - search={}", search);

        return studentRepository.search(search, pageable).map(this::mapToSummaryDTO);
    }

    @Transactional(readOnly = true)
    public Page<StudentLoanHistoryDTO> findLoanHistoryByRegistration(String registration, Pageable pageable) {
        log.info("Buscando histórico de empréstimos do aluno matrícula: {}", registration);

        studentRepository.findByRegistrationNumber(registration)
                .orElseThrow(() -> new StudentNotFoundException(registration));

        List<StudentLoanHistoryDTO> history = new ArrayList<>();

        loanItemRepository.findByStudentRegistrationNumber(registration).stream()
                .collect(Collectors.groupingBy(item -> item.getLoan().getId()))
                .values()
                .forEach(items -> history.add(toCheckoutDTO(items)));

        loanReturnRepository.findByStudentRegistrationNumber(registration).stream()
                .collect(Collectors.groupingBy(
                        lr -> Map.entry(lr.getLoanItem().getLoan().getId(), lr.getReturnDate())))
                .values()
                .forEach(returns -> history.add(toReturnDTO(returns)));

        history.sort(Comparator.comparing(StudentLoanHistoryDTO::getEventDate).reversed());

        log.info("Encontrados {} evento(s) de histórico para matrícula: {}", history.size(), registration);

        return paginate(history, pageable);
    }

    @Transactional(readOnly = true)
    public StudentResponse findByRegistrationNumber(String registration) {
        log.info("Buscando aluno pela matrícula: {}", registration);

        Student student = studentRepository.findByRegistrationNumber(registration)
                .orElseThrow(() -> new StudentNotFoundException(registration));

        return convertToStudentResponse(student);
    }

    @Transactional
    public StudentResponse createStudent(StudentCreateRequest request) {
        log.info("Cadastrando aluno com matrícula: {}", request.registrationNumber());

        studentRepository.findByRegistrationNumber(request.registrationNumber())
                .ifPresent(existing -> {
                    throw new DuplicateRegistrationNumberException(request.registrationNumber());
                });

        Student student = new Student();
        student.setName(request.name());
        student.setRegistrationNumber(request.registrationNumber());
        student.setEmail(request.email());
        student.setPhone(request.phone());
        student.setReliabilityRate(BigDecimal.valueOf(100));
        student.setRegistrationDate(LocalDateTime.now());

        Student saved = studentRepository.save(student);

        log.info("Aluno cadastrado com id: {}", saved.getId());

        return convertToStudentResponse(saved);
    }

    /**
     * Exclui um aluno (RF18). Bloqueia se houver empréstimo ativo (não devolvido); empréstimos já
     * concluídos não impedem a exclusão, mas são apagados em cascata (loan_return → loan_item →
     * loan) já que loan.student_id é obrigatório e não há como manter o histórico sem o aluno.
     */
    @Transactional
    public void deleteStudent(Long studentId) {
        log.info("Excluindo aluno id: {}", studentId);

        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));

        if (!loanRepository.findActiveLoansByStudent(student).isEmpty()) {
            throw new StudentDeletionNotAllowedException(
                    "Aluno com empréstimo em andamento não pode ser excluído");
        }

        loanReturnRepository.deleteByStudentId(studentId);
        loanItemRepository.deleteByStudentId(studentId);
        loanRepository.deleteByStudentId(studentId);
        studentRepository.delete(student);

        log.info("Aluno excluído com ID: {}", studentId);
    }

    /**
     * Busca o aluno pela matrícula e o cria na primeira vez (RF12, RF14, RF15, RN06).
     * A matrícula só identifica o aluno no nosso banco; nome, e-mail e telefone vêm do técnico.
     * Aluno já cadastrado não é sobrescrito: só e-mail/telefone que estiverem faltando são completados.
     * Sem matrícula não há chave de busca, então um novo aluno (sem matrícula) é criado.
     */
    @Transactional
    public Student findOrCreateByRegistrationNumber(
            String registrationNumber, String name, String email, String phone) {
        if (registrationNumber == null || registrationNumber.isBlank()) {
            log.info("Cadastrando aluno sem matrícula");
            return studentRepository.save(newStudent(name, email, phone));
        }

        Student student = studentRepository.findByRegistrationNumber(registrationNumber).orElse(null);
        if (student == null) {
            log.info("Matrícula {} nova; cadastrando aluno", registrationNumber);
            studentRepository.insertIfAbsent(registrationNumber, name, email, phone);
            student = studentRepository.findByRegistrationNumber(registrationNumber)
                    .orElseThrow(() -> new IllegalStateException(
                            "Aluno não encontrado após cadastro: " + registrationNumber));
        }

        if (completeMissingData(student, email, phone)) {
            log.info("Dados faltantes do aluno {} completados", registrationNumber);
            studentRepository.save(student);
        }
        return student;
    }

    /**
     * Penaliza a confiabilidade do aluno após devolução em atraso (chamado por
     * LoanService.registerReturn). Desconta um valor fixo por devolução em atraso, nunca abaixo
     * de zero; devolução em dia não altera a taxa.
     */
    @Transactional
    public void applyLateReturnPenalty(Long studentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
        BigDecimal penalized = student.getReliabilityRate().subtract(LATE_RETURN_RELIABILITY_PENALTY);
        student.setReliabilityRate(penalized.max(BigDecimal.ZERO));
        studentRepository.save(student);
        log.info("Confiabilidade do aluno {} reduzida para {}% por devolução em atraso",
                studentId, student.getReliabilityRate());
    }

    private boolean completeMissingData(Student student, String email, String phone) {
        boolean changed = false;
        if (isBlank(student.getEmail()) && !isBlank(email)) {
            student.setEmail(email);
            changed = true;
        }
        if (isBlank(student.getPhone()) && !isBlank(phone)) {
            student.setPhone(phone);
            changed = true;
        }
        return changed;
    }

    private Student newStudent(String name, String email, String phone) {
        Student student = new Student();
        student.setName(name);
        student.setEmail(email);
        student.setPhone(phone);
        student.setReliabilityRate(BigDecimal.valueOf(100));
        student.setRegistrationDate(LocalDateTime.now());
        return student;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private StudentSummaryDTO mapToSummaryDTO(Student student) {
        String professorName = loanRepository.findTopByStudentOrderByCheckoutDateDesc(student)
                .map(loan -> loan.getResponsibleProfessor().getName())
                .orElse(null);
        boolean overdue = loanRepository.hasOverdueLoan(student, LocalDateTime.now());

        return StudentSummaryDTO.builder()
                .id(student.getId())
                .name(student.getName())
                .registrationNumber(student.getRegistrationNumber())
                .email(student.getEmail())
                .phone(student.getPhone())
                .reliabilityRate(student.getReliabilityRate())
                .professorName(professorName)
                .overdue(overdue)
                .registrationDate(student.getRegistrationDate())
                .build();
    }

    private StudentResponse convertToStudentResponse(Student student) {
        return new StudentResponse(
                student.getId(),
                student.getName(),
                student.getRegistrationNumber(),
                student.getEmail(),
                student.getPhone(),
                student.getReliabilityRate(),
                student.getRegistrationDate());
    }

    private ActiveLoanDTO convertToDTO(Loan loan) {
        return ActiveLoanDTO.builder()
                .loanId(loan.getId())
                .checkoutDate(loan.getCheckoutDate())
                .expectedReturnDate(loan.getExpectedReturnDate())
                .extendedDate(loan.getExtendedDate())
                .loanStatus(loan.getLoanStatus())
                .items(convertLoanItemsToDTO(loan.getLoanItems()))
                .build();
    }

    private List<ActiveLoanItemDTO> convertLoanItemsToDTO(List<LoanItem> loanItems) {
        if (loanItems == null || loanItems.isEmpty()) {
            return List.of();
        }

        return loanItems.stream()
                .map(item -> ActiveLoanItemDTO.builder()
                        .loanItemId(item.getId())
                        .equipmentId(item.getEquipment().getId())
                        .equipmentName(item.getEquipment().getName())
                        .checkoutPhoto(item.getCheckoutPhoto())
                        .checkoutCondition(item.getCheckoutCondition())
                        .itemStatus(item.getItemStatus())
                        .build())
                .toList();
    }

    private StudentLoanHistoryDTO toCheckoutDTO(List<LoanItem> items) {
        Loan loan = items.get(0).getLoan();
        Equipment equipment = items.get(0).getEquipment();
        return StudentLoanHistoryDTO.builder()
                .loanId(loan.getId())
                .eventType(EVENT_TYPE_CHECKOUT)
                .eventDate(loan.getCheckoutDate())
                .equipmentId(equipment.getId())
                .equipmentName(equipment.getName())
                .professorName(loan.getResponsibleProfessor().getName())
                .quantity(items.size())
                .build();
    }

    // Uma devolução agrupa os LoanReturn do mesmo empréstimo com a mesma return_date: unidades
    // devolvidas em momentos diferentes (devolução parcial) continuam como eventos separados.
    private StudentLoanHistoryDTO toReturnDTO(List<LoanReturn> returns) {
        LoanReturn first = returns.get(0);
        Loan loan = first.getLoanItem().getLoan();
        Equipment equipment = first.getLoanItem().getEquipment();
        return StudentLoanHistoryDTO.builder()
                .loanId(loan.getId())
                .eventType(EVENT_TYPE_RETURN)
                .eventDate(first.getReturnDate())
                .equipmentId(equipment.getId())
                .equipmentName(equipment.getName())
                .professorName(loan.getResponsibleProfessor().getName())
                .quantity(returns.size())
                .returnCondition(first.getReturnCondition())
                .build();
    }

    private Page<StudentLoanHistoryDTO> paginate(List<StudentLoanHistoryDTO> history, Pageable pageable) {
        long total = history.size();
        long start = pageable.getOffset();

        if (start >= total) {
            return new PageImpl<>(List.of(), pageable, total);
        }

        int startIndex = (int) start;
        int endIndex = (int) Math.min(start + pageable.getPageSize(), total);
        return new PageImpl<>(history.subList(startIndex, endIndex), pageable, total);
    }
}