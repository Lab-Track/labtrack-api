package com.labtrack.labtrack.service;

import com.labtrack.labtrack.dto.EquipmentHistoryDTO;
import com.labtrack.labtrack.dto.EquipmentRequestDTO;
import com.labtrack.labtrack.dto.EquipmentResponseDTO;
import com.labtrack.labtrack.dto.EquipmentStatusUpdateRequestDTO;
import com.labtrack.labtrack.dto.EquipmentUnitDTO;
import com.labtrack.labtrack.dto.ProjectResponseDTO;
import com.labtrack.labtrack.exception.EquipmentDeletionNotAllowedException;
import com.labtrack.labtrack.exception.EquipmentNotFoundException;
import com.labtrack.labtrack.exception.EquipmentStatusChangeNotAllowedException;
import com.labtrack.labtrack.exception.EquipmentUpdateNotAllowedException;
import com.labtrack.labtrack.exception.ProjectNotFoundException;
import com.labtrack.labtrack.model.Equipment;
import com.labtrack.labtrack.model.EquipmentStatus;
import com.labtrack.labtrack.model.EquipmentUnit;
import com.labtrack.labtrack.model.Loan;
import com.labtrack.labtrack.model.LoanItem;
import com.labtrack.labtrack.model.LoanReturn;
import com.labtrack.labtrack.model.Project;
import com.labtrack.labtrack.model.StatusHistory;
import com.labtrack.labtrack.model.Technician;
import com.labtrack.labtrack.repository.EquipmentRepository;
import com.labtrack.labtrack.repository.EquipmentUnitRepository;
import com.labtrack.labtrack.repository.LoanItemRepository;
import com.labtrack.labtrack.repository.LoanReturnRepository;
import com.labtrack.labtrack.repository.ProjectRepository;
import com.labtrack.labtrack.repository.StatusHistoryRepository;
import com.labtrack.labtrack.repository.TechnicianRepository;
import com.labtrack.labtrack.exception.EquipmentUnitNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EquipmentService {

    private static final String EVENT_TYPE_CHECKOUT = "RETIRADA";
    private static final String EVENT_TYPE_RETURN = "DEVOLUCAO";
    private static final String ITEM_STATUS_LOANED = "loaned";
    private static final String DEFAULT_CATEGORY = "Sem categoria";

    private final EquipmentRepository equipmentRepository;
    private final EquipmentUnitRepository equipmentUnitRepository;
    private final LoanItemRepository loanItemRepository;
    private final LoanReturnRepository loanReturnRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final TechnicianRepository technicianRepository;
    private final ProjectRepository projectRepository;

    @Transactional
    public EquipmentResponseDTO createEquipment(EquipmentRequestDTO request) {
        log.info("Criando novo equipamento: {}", request.getName());

        Equipment equipment = new Equipment();
        equipment.setName(request.getName());
        // placeholder unico ate o INSERT gerar o id; o codigo real depende dele (EQP-0001 = id 1)
        equipment.setCode(UUID.randomUUID().toString());
        equipment.setIdentificationPhoto(request.getIdentificationPhoto());
        equipment.setCurrentStatus(
                request.getCurrentStatus() != null ? request.getCurrentStatus() : EquipmentStatus.DISPONIVEL);
        equipment.setCategory(
                request.getCategory() != null && !request.getCategory().isBlank()
                        ? request.getCategory() : DEFAULT_CATEGORY);
        equipment.setLaboratory(request.getLaboratory());
        equipment.setQuantity(request.getQuantity());

        if (request.getProjectId() != null) {
            Project project = projectRepository.findById(request.getProjectId())
                    .orElseThrow(() -> new ProjectNotFoundException(request.getProjectId()));
            equipment.setProject(project);
        }

        Equipment savedEquipment = equipmentRepository.save(equipment);

        savedEquipment.setCode(generateCode(savedEquipment.getId()));
        savedEquipment = equipmentRepository.save(savedEquipment);

        createUnits(savedEquipment, savedEquipment.getQuantity(), savedEquipment.getCurrentStatus());

        log.info("Equipamento criado com ID: {} e codigo: {}", savedEquipment.getId(), savedEquipment.getCode());

        return mapToResponseDTO(savedEquipment);
    }

    private void createUnits(Equipment equipment, int count, EquipmentStatus status) {
        for (int i = 1; i <= count; i++) {
            EquipmentUnit unit = new EquipmentUnit();
            unit.setEquipment(equipment);
            unit.setUnitNumber(i);
            unit.setStatus(status);
            equipmentUnitRepository.save(unit);
        }
    }

    // PUT: substitui os dados cadastrais. code (patrimônio) e status ficam como estão; o status só
    // muda pelo PATCH /{id}/status.
    @Transactional
    public EquipmentResponseDTO updateEquipment(Long equipmentId, EquipmentRequestDTO request) {
        log.info("Atualizando equipamento id: {}", equipmentId);

        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new EquipmentNotFoundException(equipmentId));

        long loanedUnits = equipmentUnitRepository.countByEquipmentIdAndStatus(equipmentId, EquipmentStatus.EMPRESTADO);
        if (request.getQuantity() < loanedUnits) {
            throw new EquipmentUpdateNotAllowedException(
                    "Quantidade total (" + request.getQuantity() + ") não pode ser menor que as "
                            + loanedUnits + " unidade(s) emprestada(s) no momento");
        }

        Project project = null;
        if (request.getProjectId() != null) {
            project = projectRepository.findById(request.getProjectId())
                    .orElseThrow(() -> new ProjectNotFoundException(request.getProjectId()));
        }

        equipment.setName(request.getName());
        equipment.setIdentificationPhoto(request.getIdentificationPhoto());
        equipment.setCategory(
                request.getCategory() != null && !request.getCategory().isBlank()
                        ? request.getCategory() : DEFAULT_CATEGORY);
        equipment.setLaboratory(request.getLaboratory());
        adjustUnitCount(equipment, request.getQuantity());
        equipment.setQuantity(request.getQuantity());
        equipment.setProject(project);

        Equipment savedEquipment = equipmentRepository.save(equipment);
        recomputeAggregateStatus(savedEquipment);

        log.info("Equipamento atualizado com ID: {}", equipmentId);

        return mapToResponseDTO(savedEquipment);
    }

    // Cria/remove unidades pra acompanhar a mudança de qtdTotal. Ao reduzir, prioriza remover
    // unidades DISPONIVEL (as de maior unit_number primeiro); se não houver DISPONIVEL suficientes,
    // remove também MANUTENCAO/DANIFICADO/INATIVO (não funcionais, tanto faz remover). Unidades
    // EMPRESTADO nunca são removidas — a checagem de loanedUnits acima já garante que não é preciso.
    private void adjustUnitCount(Equipment equipment, int newQuantity) {
        int currentQuantity = equipment.getQuantity();
        if (newQuantity == currentQuantity) {
            return;
        }
        if (newQuantity > currentQuantity) {
            int nextUnitNumber = equipmentUnitRepository.findTopByEquipmentIdOrderByUnitNumberDesc(equipment.getId())
                    .map(unit -> unit.getUnitNumber() + 1)
                    .orElse(1);
            for (int i = 0; i < newQuantity - currentQuantity; i++) {
                EquipmentUnit unit = new EquipmentUnit();
                unit.setEquipment(equipment);
                unit.setUnitNumber(nextUnitNumber + i);
                unit.setStatus(EquipmentStatus.DISPONIVEL);
                equipmentUnitRepository.save(unit);
            }
            return;
        }

        int toRemove = currentQuantity - newQuantity;
        List<EquipmentUnit> removable = new ArrayList<>();
        for (EquipmentStatus status : List.of(EquipmentStatus.DISPONIVEL, EquipmentStatus.MANUTENCAO,
                EquipmentStatus.DANIFICADO, EquipmentStatus.INATIVO)) {
            if (removable.size() >= toRemove) break;
            removable.addAll(equipmentUnitRepository
                    .findByEquipmentIdAndStatusOrderByUnitNumberDesc(equipment.getId(), status));
        }
        if (removable.size() < toRemove) {
            throw new EquipmentUpdateNotAllowedException(
                    "Não há unidades suficientes para reduzir a quantidade total para " + newQuantity);
        }
        equipmentUnitRepository.deleteAll(removable.subList(0, toRemove));
    }

    private String generateCode(Long id) {
        return String.format("EQP-%04d", id);
    }

    @Transactional(readOnly = true)
    public Page<EquipmentResponseDTO> findAll(
            EquipmentStatus status, String search, Long projectId, Pageable pageable) {
        log.info("Listando equipamentos - status={}, search={}, projectId={}", status, search, projectId);

        if (projectId != null && !projectRepository.existsById(projectId)) {
            throw new ProjectNotFoundException(projectId);
        }

        return equipmentRepository.search(status, search, projectId, pageable).map(this::mapToResponseDTO);
    }

    @Transactional(readOnly = true)
    public EquipmentResponseDTO findById(Long equipmentId) {
        log.info("Buscando equipamento id: {}", equipmentId);
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new EquipmentNotFoundException(equipmentId));
        return mapToResponseDTO(equipment);
    }

    @Transactional
    public void deleteEquipment(Long equipmentId) {
        log.info("Excluindo equipamento id: {}", equipmentId);

        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new EquipmentNotFoundException(equipmentId));

        if (hasActiveLoan(equipment)) {
            throw new EquipmentDeletionNotAllowedException(
                    "Equipamento com empréstimo ativo não pode ser excluído");
        }

        if (loanItemRepository.existsByEquipmentId(equipmentId)) {
            throw new EquipmentDeletionNotAllowedException(
                    "Equipamento com histórico de empréstimos não pode ser excluído; use o status INATIVO");
        }

        statusHistoryRepository.deleteByEquipmentId(equipmentId);
        equipmentRepository.delete(equipment);

        log.info("Equipamento excluído com ID: {}", equipmentId);
    }

    // Ação em massa: aplica o novo status a todas as unidades que não estão emprestadas agora
    // (unidades emprestadas só mudam de status quando a devolução acontece). Pra mudar uma única
    // unidade específica (ex.: só 1 de 2 ferros de solda quebrou), use updateUnitStatus.
    @Transactional
    public EquipmentResponseDTO updateStatus(
            Long equipmentId, EquipmentStatusUpdateRequestDTO request, String technicianLogin) {
        log.info("Alterando status do equipamento id: {} para {}", equipmentId, request.getStatus());

        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new EquipmentNotFoundException(equipmentId));

        EquipmentStatus newStatus = request.getStatus();
        if (newStatus == EquipmentStatus.EMPRESTADO) {
            throw new EquipmentStatusChangeNotAllowedException(
                    "O status EMPRESTADO é definido pelo empréstimo e não pode ser alterado manualmente");
        }

        List<EquipmentUnit> units = equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(equipmentId);
        List<EquipmentUnit> changeable = units.stream()
                .filter(unit -> unit.getStatus() != EquipmentStatus.EMPRESTADO)
                .toList();
        if (changeable.isEmpty()) {
            throw new EquipmentStatusChangeNotAllowedException(
                    "Equipamento com empréstimo ativo não pode ter o status alterado");
        }

        Technician technician = technicianRepository.findByLogin(technicianLogin)
                .orElseThrow(() -> new IllegalStateException(
                        "Técnico autenticado não encontrado: " + technicianLogin));

        for (EquipmentUnit unit : changeable) {
            changeUnitStatus(equipment, unit, newStatus, technician, request.getReason());
        }

        recomputeAggregateStatus(equipment);

        log.info("Status do equipamento id: {} alterado pra {} em {} unidade(s)",
                equipmentId, newStatus, changeable.size());

        return mapToResponseDTO(equipment);
    }

    @Transactional(readOnly = true)
    public List<EquipmentUnitDTO> listUnits(Long equipmentId) {
        equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new EquipmentNotFoundException(equipmentId));

        return equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(equipmentId).stream()
                .map(this::mapUnitToDTO)
                .toList();
    }

    // Muda o status de UMA unidade específica (ex.: 1 de 2 ferros de solda idênticos quebrou),
    // sem afetar as demais unidades do mesmo equipamento.
    @Transactional
    public EquipmentUnitDTO updateUnitStatus(
            Long equipmentId, Long unitId, EquipmentStatusUpdateRequestDTO request, String technicianLogin) {
        log.info("Alterando status da unidade {} do equipamento {} para {}",
                unitId, equipmentId, request.getStatus());

        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new EquipmentNotFoundException(equipmentId));
        EquipmentUnit unit = equipmentUnitRepository.findById(unitId)
                .filter(candidate -> candidate.getEquipment().getId().equals(equipmentId))
                .orElseThrow(() -> new EquipmentUnitNotFoundException(equipmentId, unitId));

        EquipmentStatus newStatus = request.getStatus();
        if (newStatus == EquipmentStatus.EMPRESTADO) {
            throw new EquipmentStatusChangeNotAllowedException(
                    "O status EMPRESTADO é definido pelo empréstimo e não pode ser alterado manualmente");
        }
        if (unit.getStatus() == EquipmentStatus.EMPRESTADO) {
            throw new EquipmentStatusChangeNotAllowedException(
                    "Unidade com empréstimo ativo não pode ter o status alterado");
        }

        Technician technician = technicianRepository.findByLogin(technicianLogin)
                .orElseThrow(() -> new IllegalStateException(
                        "Técnico autenticado não encontrado: " + technicianLogin));

        changeUnitStatus(equipment, unit, newStatus, technician, request.getReason());
        recomputeAggregateStatus(equipment);

        log.info("Status da unidade {} do equipamento {} alterado para {}", unitId, equipmentId, newStatus);

        return mapUnitToDTO(unit);
    }

    // PATCH idempotente: repetir o status atual da unidade não gera registro no histórico.
    private void changeUnitStatus(
            Equipment equipment, EquipmentUnit unit, EquipmentStatus newStatus,
            Technician technician, String reason) {
        if (unit.getStatus() == newStatus) {
            return;
        }

        StatusHistory history = new StatusHistory();
        history.setEquipment(equipment);
        history.setPreviousStatus(unit.getStatus().name());
        history.setNewStatus(newStatus.name());
        history.setChangeDate(LocalDateTime.now());
        history.setTechnician(technician);
        history.setReason("Unidade #" + unit.getUnitNumber() + (reason != null && !reason.isBlank() ? " — " + reason : ""));
        statusHistoryRepository.save(history);

        unit.setStatus(newStatus);
        equipmentUnitRepository.save(unit);
    }

    // Equipment.currentStatus é um agregado derivado das unidades (DISPONIVEL se qualquer unidade
    // estiver livre, senão EMPRESTADO se qualquer uma estiver emprestada, e assim por diante) —
    // chamado depois de qualquer mudança de status de unidade, empréstimo ou devolução, pra manter
    // a listagem (filtro por status) e a RN01 (bloqueio de empréstimo) coerentes.
    @Transactional
    public void recomputeAggregateStatus(Equipment equipment) {
        List<EquipmentUnit> units = equipmentUnitRepository.findByEquipmentIdOrderByUnitNumber(equipment.getId());
        EquipmentStatus aggregate = computeAggregateStatus(units);
        if (aggregate != equipment.getCurrentStatus()) {
            equipment.setCurrentStatus(aggregate);
            equipmentRepository.save(equipment);
        }
    }

    private EquipmentStatus computeAggregateStatus(List<EquipmentUnit> units) {
        for (EquipmentStatus priority : List.of(EquipmentStatus.DISPONIVEL, EquipmentStatus.EMPRESTADO,
                EquipmentStatus.MANUTENCAO, EquipmentStatus.DANIFICADO)) {
            if (units.stream().anyMatch(unit -> unit.getStatus() == priority)) {
                return priority;
            }
        }
        return EquipmentStatus.INATIVO;
    }

    private EquipmentUnitDTO mapUnitToDTO(EquipmentUnit unit) {
        return EquipmentUnitDTO.builder()
                .id(unit.getId())
                .unitNumber(unit.getUnitNumber())
                .status(unit.getStatus())
                .build();
    }

    @Transactional(readOnly = true)
    public Page<EquipmentHistoryDTO> findLoanHistoryByEquipmentId(Long equipmentId, Pageable pageable) {
        log.info("Buscando histórico de empréstimos do equipamento id: {}", equipmentId);

        equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new EquipmentNotFoundException(equipmentId));

        List<EquipmentHistoryDTO> history = new ArrayList<>();

        loanItemRepository.findByEquipmentId(equipmentId).stream()
                .collect(Collectors.groupingBy(item -> item.getLoan().getId()))
                .values()
                .forEach(items -> history.add(toCheckoutDTO(items)));

        loanReturnRepository.findByEquipmentId(equipmentId).stream()
                .collect(Collectors.groupingBy(
                        lr -> Map.entry(lr.getLoanItem().getLoan().getId(), lr.getReturnDate())))
                .values()
                .forEach(returns -> history.add(toReturnDTO(returns)));

        history.sort(Comparator.comparing(EquipmentHistoryDTO::getEventDate).reversed());

        log.info("Encontrados {} eventos de histórico para equipamento id: {}", history.size(), equipmentId);

        return paginate(history, pageable);
    }

    // O status vale para a linha inteira; os loan_item são a fonte de verdade de empréstimo em aberto.
    private boolean hasActiveLoan(Equipment equipment) {
        return equipment.getCurrentStatus() == EquipmentStatus.EMPRESTADO
                || loanItemRepository.existsByEquipmentIdAndItemStatus(equipment.getId(), ITEM_STATUS_LOANED);
    }

    private EquipmentResponseDTO mapToResponseDTO(Equipment equipment) {
        long availableUnits = equipmentUnitRepository
                .countByEquipmentIdAndStatus(equipment.getId(), EquipmentStatus.DISPONIVEL);

        return EquipmentResponseDTO.builder()
                .id(equipment.getId())
                .name(equipment.getName())
                .code(equipment.getCode())
                .identificationPhoto(equipment.getIdentificationPhoto())
                .currentStatus(equipment.getCurrentStatus())
                .category(equipment.getCategory())
                .laboratory(equipment.getLaboratory())
                .project(mapProjectToDTO(equipment.getProject()))
                .availableQuantity((int) availableUnits)
                .quantity(equipment.getQuantity())
                .createdAt(equipment.getCreatedAt())
                .build();
    }

    private ProjectResponseDTO mapProjectToDTO(Project project) {
        if (project == null) {
            return null;
        }
        return ProjectResponseDTO.builder()
                .id(project.getId())
                .name(project.getName())
                .professorId(project.getProfessor().getId())
                .professorName(project.getProfessor().getName())
                .build();
    }

    // Uma retirada agrupa todos os LoanItem do mesmo empréstimo: checkout_date é do Loan,
    // então todas as unidades retiradas juntas compartilham a mesma data.
    private EquipmentHistoryDTO toCheckoutDTO(List<LoanItem> items) {
        Loan loan = items.get(0).getLoan();
        return EquipmentHistoryDTO.builder()
                .loanId(loan.getId())
                .eventType(EVENT_TYPE_CHECKOUT)
                .eventDate(loan.getCheckoutDate())
                .studentName(loan.getStudent().getName())
                .professorName(loan.getResponsibleProfessor().getName())
                .quantity(items.size())
                .build();
    }

    // Uma devolução agrupa os LoanReturn do mesmo empréstimo com a mesma return_date: unidades
    // devolvidas em momentos diferentes (devolução parcial) continuam como eventos separados.
    private EquipmentHistoryDTO toReturnDTO(List<LoanReturn> returns) {
        LoanReturn first = returns.get(0);
        Loan loan = first.getLoanItem().getLoan();
        return EquipmentHistoryDTO.builder()
                .loanId(loan.getId())
                .eventType(EVENT_TYPE_RETURN)
                .eventDate(first.getReturnDate())
                .studentName(loan.getStudent().getName())
                .professorName(loan.getResponsibleProfessor().getName())
                .quantity(returns.size())
                .build();
    }

    private Page<EquipmentHistoryDTO> paginate(List<EquipmentHistoryDTO> history, Pageable pageable) {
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
