package com.labtrack.labtrack.controller;

import com.labtrack.labtrack.dto.ProjectRequestDTO;
import com.labtrack.labtrack.dto.ProjectResponseDTO;
import com.labtrack.labtrack.service.ProjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
@Tag(name = "Project", description = "Endpoints for project management")
public class ProjectController {

    private final ProjectService projectService;

    @Operation(
            summary = "Listar projetos",
            description = "Lista todos os projetos cadastrados, usados para vincular equipamentos " +
                    "e para o filtro de projeto no catálogo."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de projetos retornada com sucesso"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente")
    })
    @GetMapping
    public ResponseEntity<List<ProjectResponseDTO>> getProjects() {
        log.info("Requisição GET /api/projects");
        List<ProjectResponseDTO> projects = projectService.findAll();
        log.info("Retornando {} projetos", projects.size());
        return ResponseEntity.ok(projects);
    }

    @Operation(
            summary = "Buscar projeto",
            description = "Retorna um projeto pelo ID."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Projeto retornado com sucesso"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente"),
            @ApiResponse(responseCode = "403", description = "Acesso restrito ao perfil TECNICO"),
            @ApiResponse(responseCode = "404", description = "Projeto não encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<ProjectResponseDTO> getProjectById(
            @PathVariable
            @Parameter(description = "ID do projeto", example = "5")
            Long id) {

        log.info("Requisição GET /api/projects/{}", id);

        return ResponseEntity.ok(projectService.findById(id));
    }

    @Operation(
            summary = "Cadastrar projeto",
            description = "Cadastra um projeto com seu professor responsável. O nome é único, sem diferenciar maiúsculas."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Projeto cadastrado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados obrigatórios ausentes ou inválidos"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente"),
            @ApiResponse(responseCode = "403", description = "Acesso restrito ao perfil TECNICO"),
            @ApiResponse(responseCode = "404", description = "Professor não encontrado"),
            @ApiResponse(responseCode = "409", description = "Já existe um projeto com esse nome")
    })
    @PostMapping
    public ResponseEntity<ProjectResponseDTO> createProject(@Valid @RequestBody ProjectRequestDTO request) {
        log.info("Requisição POST /api/projects - nome={}, professorId={}",
                request.getName(), request.getProfessorId());

        ProjectResponseDTO response = projectService.create(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(
            summary = "Atualizar projeto",
            description = "Substitui o nome e o professor responsável do projeto."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Projeto atualizado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados obrigatórios ausentes ou inválidos"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente"),
            @ApiResponse(responseCode = "403", description = "Acesso restrito ao perfil TECNICO"),
            @ApiResponse(responseCode = "404", description = "Projeto ou professor não encontrado"),
            @ApiResponse(responseCode = "409", description = "Já existe um projeto com esse nome")
    })
    @PutMapping("/{id}")
    public ResponseEntity<ProjectResponseDTO> updateProject(
            @PathVariable
            @Parameter(description = "ID do projeto", example = "5")
            Long id,
            @Valid @RequestBody ProjectRequestDTO request) {

        log.info("Requisição PUT /api/projects/{} - nome={}, professorId={}",
                id, request.getName(), request.getProfessorId());

        return ResponseEntity.ok(projectService.update(id, request));
    }

    @Operation(
            summary = "Excluir projeto",
            description = "Exclui um projeto que não tenha equipamento vinculado."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Projeto excluído com sucesso"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente"),
            @ApiResponse(responseCode = "403", description = "Acesso restrito ao perfil TECNICO"),
            @ApiResponse(responseCode = "404", description = "Projeto não encontrado"),
            @ApiResponse(responseCode = "409", description = "Projeto com equipamento vinculado")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProject(
            @PathVariable
            @Parameter(description = "ID do projeto", example = "5")
            Long id) {

        log.info("Requisição DELETE /api/projects/{}", id);

        projectService.delete(id);

        return ResponseEntity.noContent().build();
    }
}
