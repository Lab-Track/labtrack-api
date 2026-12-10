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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProfessorRepository professorRepository;

    @Mock
    private EquipmentRepository equipmentRepository;

    @InjectMocks
    private ProjectService projectService;

    @Test
    void shouldReturnAllProjectsMappedToResponseDTO() {
        Professor professor = new Professor();
        professor.setId(1L);
        professor.setName("Carlos Lima");

        Project project = new Project();
        project.setId(5L);
        project.setName("Sensores IoT");
        project.setProfessor(professor);

        when(projectRepository.findAllWithProfessor()).thenReturn(List.of(project));

        List<ProjectResponseDTO> result = projectService.findAll();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(5L);
        assertThat(result.get(0).getName()).isEqualTo("Sensores IoT");
        assertThat(result.get(0).getProfessorName()).isEqualTo("Carlos Lima");
    }

    @Test
    void shouldReturnEmptyList_WhenNoProjectsExist() {
        when(projectRepository.findAllWithProfessor()).thenReturn(List.of());

        List<ProjectResponseDTO> result = projectService.findAll();

        assertThat(result).isEmpty();
    }

    @Test
    void create_savesTrimmedNameAndReturnsProfessor() {
        when(professorRepository.findById(1L)).thenReturn(Optional.of(professor(1L, "Carlos Lima")));
        when(projectRepository.saveAndFlush(any(Project.class))).thenAnswer(invocation -> {
            Project project = invocation.getArgument(0);
            project.setId(5L);
            return project;
        });

        ProjectResponseDTO result = projectService.create(new ProjectRequestDTO("  SparkIMP ", 1L));

        assertThat(result.getId()).isEqualTo(5L);
        assertThat(result.getName()).isEqualTo("SparkIMP");
        assertThat(result.getProfessorId()).isEqualTo(1L);
        assertThat(result.getProfessorName()).isEqualTo("Carlos Lima");
    }

    @Test
    void create_throwsWhenNameAlreadyExists() {
        when(projectRepository.existsByNameIgnoreCase("sparkimp")).thenReturn(true);

        assertThatThrownBy(() -> projectService.create(new ProjectRequestDTO(" sparkimp ", 1L)))
                .isInstanceOf(ProjectAlreadyExistsException.class);

        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_throwsAlreadyExists_WhenConcurrentRequestWinsTheUniqueIndex() {
        when(professorRepository.findById(1L)).thenReturn(Optional.of(professor(1L, "Carlos Lima")));
        when(projectRepository.saveAndFlush(any(Project.class)))
                .thenThrow(new DataIntegrityViolationException("project_name_unique_idx"));

        assertThatThrownBy(() -> projectService.create(new ProjectRequestDTO("SparkIMP", 1L)))
                .isInstanceOf(ProjectAlreadyExistsException.class);
    }

    @Test
    void create_throwsWhenProfessorDoesNotExist() {
        when(professorRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.create(new ProjectRequestDTO("SparkIMP", 99L)))
                .isInstanceOf(ProfessorNotFoundException.class);

        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void findById_throwsWhenProjectDoesNotExist() {
        when(projectRepository.findByIdWithProfessor(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.findById(99L))
                .isInstanceOf(ProjectNotFoundException.class);
    }

    @Test
    void update_changesNameAndProfessor() {
        Project project = project(5L, "SparkIMP", professor(1L, "Carlos Lima"));
        when(projectRepository.findByIdWithProfessor(5L)).thenReturn(Optional.of(project));
        when(professorRepository.findById(2L)).thenReturn(Optional.of(professor(2L, "Ana Pereira")));
        when(projectRepository.saveAndFlush(project)).thenReturn(project);

        ProjectResponseDTO result = projectService.update(5L, new ProjectRequestDTO("Spark IMP 2 ", 2L));

        assertThat(result.getName()).isEqualTo("Spark IMP 2");
        assertThat(result.getProfessorId()).isEqualTo(2L);
        assertThat(result.getProfessorName()).isEqualTo("Ana Pereira");
    }

    @Test
    void update_throwsWhenNameBelongsToAnotherProject() {
        Project project = project(5L, "SparkIMP", professor(1L, "Carlos Lima"));
        when(projectRepository.findByIdWithProfessor(5L)).thenReturn(Optional.of(project));
        when(projectRepository.existsByNameIgnoreCaseAndIdNot("Sensores IoT", 5L)).thenReturn(true);

        assertThatThrownBy(() -> projectService.update(5L, new ProjectRequestDTO("Sensores IoT", 1L)))
                .isInstanceOf(ProjectAlreadyExistsException.class);

        assertThat(project.getName()).isEqualTo("SparkIMP");
    }

    @Test
    void delete_removesProjectWithoutEquipment() {
        Project project = project(5L, "SparkIMP", professor(1L, "Carlos Lima"));
        when(projectRepository.findByIdWithProfessor(5L)).thenReturn(Optional.of(project));

        projectService.delete(5L);

        verify(projectRepository).delete(project);
    }

    @Test
    void delete_throwsWhenProjectHasEquipment() {
        Project project = project(5L, "SparkIMP", professor(1L, "Carlos Lima"));
        when(projectRepository.findByIdWithProfessor(5L)).thenReturn(Optional.of(project));
        when(equipmentRepository.existsByProjectId(5L)).thenReturn(true);

        assertThatThrownBy(() -> projectService.delete(5L))
                .isInstanceOf(ProjectDeletionNotAllowedException.class);

        verify(projectRepository, never()).delete(any());
    }

    private Professor professor(Long id, String name) {
        Professor professor = new Professor();
        professor.setId(id);
        professor.setName(name);
        return professor;
    }

    private Project project(Long id, String name, Professor professor) {
        Project project = new Project();
        project.setId(id);
        project.setName(name);
        project.setProfessor(professor);
        return project;
    }
}
