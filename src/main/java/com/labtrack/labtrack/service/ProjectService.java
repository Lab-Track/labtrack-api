package com.labtrack.labtrack.service;

import com.labtrack.labtrack.dto.ProjectRequestDTO;
import com.labtrack.labtrack.dto.ProjectResponseDTO;
import com.labtrack.labtrack.exception.ProfessorNotFoundException;
import com.labtrack.labtrack.exception.ProjectAlreadyExistsException;
import com.labtrack.labtrack.exception.ProjectDeletionNotAllowedException;
import com.labtrack.labtrack.exception.ProjectNotFoundException;
import com.labtrack.labtrack.model.Professor;
import com.labtrack.labtrack.model.Project;
import com.labtrack.labtrack.repository.EquipmentRepository;
import com.labtrack.labtrack.repository.ProfessorRepository;
import com.labtrack.labtrack.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProfessorRepository professorRepository;
    private final EquipmentRepository equipmentRepository;

    @Transactional(readOnly = true)
    public List<ProjectResponseDTO> findAll() {
        log.info("Buscando todos os projetos");
        return projectRepository.findAllWithProfessor().stream()
                .map(this::mapToResponseDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponseDTO findById(Long projectId) {
        log.info("Buscando projeto id: {}", projectId);
        return mapToResponseDTO(getProject(projectId));
    }

    @Transactional
    public ProjectResponseDTO create(ProjectRequestDTO request) {
        String name = request.getName().trim();
        log.info("Cadastrando projeto: {}", name);

        if (projectRepository.existsByNameIgnoreCase(name)) {
            throw new ProjectAlreadyExistsException(name);
        }

        Project project = new Project();
        project.setName(name);
        project.setProfessor(getProfessor(request.getProfessorId()));
        Project saved = saveWithUniqueName(project);

        log.info("Projeto cadastrado com id: {}", saved.getId());

        return mapToResponseDTO(saved);
    }

    @Transactional
    public ProjectResponseDTO update(Long projectId, ProjectRequestDTO request) {
        String name = request.getName().trim();
        log.info("Atualizando projeto id: {}", projectId);

        Project project = getProject(projectId);

        if (projectRepository.existsByNameIgnoreCaseAndIdNot(name, projectId)) {
            throw new ProjectAlreadyExistsException(name);
        }

        Professor professor = getProfessor(request.getProfessorId());
        project.setName(name);
        project.setProfessor(professor);
        Project saved = saveWithUniqueName(project);

        log.info("Projeto atualizado com id: {}", projectId);

        return mapToResponseDTO(saved);
    }

    @Transactional
    public void delete(Long projectId) {
        log.info("Excluindo projeto id: {}", projectId);

        Project project = getProject(projectId);

        if (equipmentRepository.existsByProjectId(projectId)) {
            throw new ProjectDeletionNotAllowedException(
                    "Projeto com equipamento vinculado não pode ser excluído");
        }

        projectRepository.delete(project);

        log.info("Projeto excluído com id: {}", projectId);
    }

    // Dois cadastros simultâneos do mesmo nome passam juntos pela checagem acima; quem perde a corrida
    // esbarra no índice único (V14). O flush traz esse erro para cá, onde ainda dá para responder 409.
    private Project saveWithUniqueName(Project project) {
        try {
            return projectRepository.saveAndFlush(project);
        } catch (DataIntegrityViolationException ex) {
            throw new ProjectAlreadyExistsException(project.getName());
        }
    }

    private Project getProject(Long projectId) {
        return projectRepository.findByIdWithProfessor(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));
    }

    private Professor getProfessor(Long professorId) {
        return professorRepository.findById(professorId)
                .orElseThrow(() -> new ProfessorNotFoundException(professorId));
    }

    private ProjectResponseDTO mapToResponseDTO(Project project) {
        return ProjectResponseDTO.builder()
                .id(project.getId())
                .name(project.getName())
                .professorId(project.getProfessor().getId())
                .professorName(project.getProfessor().getName())
                .build();
    }
}
