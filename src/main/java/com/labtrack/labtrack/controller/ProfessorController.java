package com.labtrack.labtrack.controller;

import com.labtrack.labtrack.dto.ProfessorCreateRequestDTO;
import com.labtrack.labtrack.dto.ProfessorResponseDTO;
import com.labtrack.labtrack.service.ProfessorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/professors")
@RequiredArgsConstructor
@Tag(name = "Professors", description = "Endpoints for professor management")
public class ProfessorController {

    private final ProfessorService professorService;

    @Operation(
            summary = "Listar professores",
            description = "Lista todos os professores cadastrados, usados para selecionar o professor " +
                    "responsável no registro de empréstimo."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de professores retornada com sucesso"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente")
    })
    @GetMapping
    public ResponseEntity<List<ProfessorResponseDTO>> getProfessors() {
        log.info("Requisição GET /api/professors");
        List<ProfessorResponseDTO> professors = professorService.findAll();
        log.info("Retornando {} professores", professors.size());
        return ResponseEntity.ok(professors);
    }

    @Operation(
            summary = "Cadastrar professor",
            description = "Cadastra um professor, que pode então ser responsável por projetos e empréstimos. O e-mail é único."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Professor cadastrado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados obrigatórios ausentes ou inválidos"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente"),
            @ApiResponse(responseCode = "403", description = "Acesso restrito ao perfil TECNICO"),
            @ApiResponse(responseCode = "409", description = "E-mail já cadastrado")
    })
    @PostMapping
    public ResponseEntity<ProfessorResponseDTO> createProfessor(
            @Valid @RequestBody ProfessorCreateRequestDTO request) {

        log.info("Requisição POST /api/professors");

        ProfessorResponseDTO response = professorService.create(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
