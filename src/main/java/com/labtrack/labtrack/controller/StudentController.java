package com.labtrack.labtrack.controller;

import com.labtrack.labtrack.dto.ActiveLoanDTO;
import com.labtrack.labtrack.dto.StudentCreateRequest;
import com.labtrack.labtrack.dto.StudentLoanHistoryDTO;
import com.labtrack.labtrack.dto.StudentResponse;
import com.labtrack.labtrack.dto.StudentSummaryDTO;
import com.labtrack.labtrack.service.StudentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@Validated
@RestController
@RequestMapping("/api/students")
@RequiredArgsConstructor
@Tag(name = "Student", description = "Endpoints for student management")
public class StudentController {

    private final StudentService studentService;

    @Operation(
            summary = "Listar alunos (RF18)",
            description = "Lista os alunos cadastrados de forma paginada, com busca opcional por nome ou " +
                    "matrícula. Ordenado por data de cadastro decrescente (mais recente primeiro)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de alunos retornada com sucesso"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente")
    })
    @GetMapping
    public ResponseEntity<Page<StudentSummaryDTO>> listStudents(
            @RequestParam(required = false)
            @Parameter(description = "Busca por nome ou matrícula", example = "joão")
            String search,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Número da página não pode ser negativo")
            @Parameter(description = "Número da página (0-based)", example = "0")
            int page,
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Tamanho da página deve ser maior ou igual a 1")
            @Max(value = 100, message = "Tamanho da página não pode ser maior que 100")
            @Parameter(description = "Tamanho da página", example = "10")
            int size) {

        log.info("Requisição GET /api/students - search={}, page={}, size={}", search, page, size);

        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(studentService.findAll(search, pageable));
    }

    @Operation(
            summary = "Histórico completo de empréstimos do aluno (tela 12 / Perfil do aluno)",
            description = "Lista todos os eventos de empréstimo (retiradas e devoluções) do aluno, " +
                    "ativos e já devolvidos, paginado, mais recentes primeiro."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Histórico retornado com sucesso"),
            @ApiResponse(responseCode = "404", description = "Aluno não encontrado para a matrícula informada"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente")
    })
    @GetMapping("/{registration}/loans")
    public ResponseEntity<Page<StudentLoanHistoryDTO>> getLoanHistory(
            @PathVariable
            @NotBlank(message = "Registration number cannot be empty")
            @Parameter(description = "Matrícula do aluno", example = "2021001")
            String registration,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Número da página não pode ser negativo")
            @Parameter(description = "Número da página (0-based)", example = "0")
            int page,
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Tamanho da página deve ser maior ou igual a 1")
            @Max(value = 100, message = "Tamanho da página não pode ser maior que 100")
            @Parameter(description = "Tamanho da página", example = "10")
            int size) {

        log.info("Requisição GET /api/students/{}/loans - page={}, size={}", registration, page, size);

        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(studentService.findLoanHistoryByRegistration(registration, pageable));
    }

    @Operation(
            summary = "Get student's active loans (RF06)",
            description = "Returns all active loans of a student by registration number. " +
                    "Includes checkout date, expected return date and equipment list."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Active loans list returned successfully"),
            @ApiResponse(responseCode = "404", description = "Student not found"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - Invalid or missing JWT token")
    })
    @GetMapping("/{registration}/active-loans")
    public ResponseEntity<List<ActiveLoanDTO>> getActiveLoans(
            @PathVariable
            @NotBlank(message = "Registration number cannot be empty")
            @Parameter(description = "Student registration number", example = "2021001")
            String registration) {

        log.info("Request GET /api/students/{}/active-loans", registration);

        List<ActiveLoanDTO> activeLoans = studentService.findActiveLoansByRegistration(registration);
        log.info("Returning {} active loans for registration: {}", activeLoans.size(), registration);

        return ResponseEntity.ok(activeLoans);
    }

    @Operation(
            summary = "Buscar aluno por matrícula",
            description = "Retorna os dados cadastrais do aluno pela matrícula, usado para preencher " +
                    "automaticamente o formulário de empréstimo quando o aluno já existe."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Aluno encontrado"),
            @ApiResponse(responseCode = "404", description = "Aluno não encontrado para a matrícula informada"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - Invalid or missing JWT token")
    })
    @GetMapping("/{registration}")
    public ResponseEntity<StudentResponse> getByRegistration(
            @PathVariable
            @Parameter(description = "Student registration number", example = "2021001")
            String registration) {

        log.info("Request GET /api/students/{}", registration);

        return ResponseEntity.ok(studentService.findByRegistrationNumber(registration));
    }

    @Operation(
            summary = "Register student manually (RF18)",
            description = "Registers a student by name, registration number, email and phone, without linking to a loan."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Student registered successfully"),
            @ApiResponse(responseCode = "400", description = "Missing or invalid required fields"),
            @ApiResponse(responseCode = "409", description = "Registration number already registered"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - Invalid or missing JWT token")
    })
    @PostMapping
    public ResponseEntity<StudentResponse> createStudent(@Valid @RequestBody StudentCreateRequest request) {
        log.info("Request POST /api/students, registration: {}", request.registrationNumber());

        StudentResponse response = studentService.createStudent(request);

        log.info("Student registered successfully, id: {}", response.id());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(
            summary = "Excluir aluno (RF18)",
            description = "Exclui permanentemente um aluno sem empréstimo ativo. Empréstimos já " +
                    "concluídos do aluno são excluídos em cascata junto com o cadastro."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Aluno excluído com sucesso"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente"),
            @ApiResponse(responseCode = "404", description = "Aluno não encontrado"),
            @ApiResponse(responseCode = "409", description = "Aluno com empréstimo ativo")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteStudent(
            @PathVariable
            @Parameter(description = "ID do aluno", example = "1")
            Long id) {

        log.info("Requisição DELETE /api/students/{}", id);

        studentService.deleteStudent(id);

        return ResponseEntity.noContent().build();
    }
}
