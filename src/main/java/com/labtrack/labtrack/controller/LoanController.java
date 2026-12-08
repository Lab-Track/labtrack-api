package com.labtrack.labtrack.controller;

import com.labtrack.labtrack.dto.LoanRequestDTO;
import com.labtrack.labtrack.dto.LoanResponseDTO;
import com.labtrack.labtrack.dto.LoanReturnRequestDTO;
import com.labtrack.labtrack.dto.LoanReturnResponseDTO;
import com.labtrack.labtrack.dto.LoanSummaryDTO;
import com.labtrack.labtrack.dto.OverdueLoanDTO;
import com.labtrack.labtrack.dto.LoanUpdateRequestDTO;
import com.labtrack.labtrack.dto.LoanUpdateResponseDTO;
import com.labtrack.labtrack.service.LoanService;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/loans")
@RequiredArgsConstructor
@Tag(name = "Loans", description = "Endpoints for loan management")
public class LoanController {

    private final LoanService loanService;

    @Operation(
            summary = "Registrar empréstimo (RF02, RF11, RF12)",
            description = "Cria o empréstimo com um item por unidade de equipamento, cada um com sua foto e " +
                    "condição de retirada. Cadastra o aluno automaticamente pela matrícula quando ele ainda " +
                    "não existe. Equipamentos que ficam sem unidades livres passam a EMPRESTADO."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Empréstimo registrado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados obrigatórios ausentes ou inválidos (ex.: foto)"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente"),
            @ApiResponse(responseCode = "404", description = "Equipamento ou professor não encontrado"),
            @ApiResponse(responseCode = "409", description = "Equipamento indisponível (RN01)"),
            @ApiResponse(responseCode = "422", description = "Aluno bloqueado por atraso (RN05) ou confiabilidade (RN07)")
    })
    @PostMapping
    public ResponseEntity<LoanResponseDTO> createLoan(
            @Valid @RequestBody LoanRequestDTO request,
            Principal principal) {

        log.info("Requisição POST /api/loans - professorId={}, itens={}",
                request.getProfessorId(), request.getItems() == null ? 0 : request.getItems().size());

        LoanResponseDTO response = loanService.createLoan(request, principal.getName());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(
            summary = "Listar empréstimos em andamento (RF03)",
            description = "Lista os empréstimos ainda não devolvidos (em andamento ou atrasados), " +
                    "mais recentes primeiro."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de empréstimos retornada com sucesso"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente")
    })
    @GetMapping
    public ResponseEntity<List<LoanSummaryDTO>> listActiveLoans() {
        log.info("Requisição GET /api/loans");

        List<LoanSummaryDTO> loans = loanService.findAllActiveLoans();

        return ResponseEntity.ok(loans);
    }

    @Operation(
            summary = "Listar empréstimos em atraso (RF10)",
            description = "Lista os empréstimos abertos cujo prazo vigente (prorrogado, se houver) já venceu, " +
                    "do prazo mais antigo para o mais recente, com dias de atraso e o contato do aluno. " +
                    "Critério de atraso: prazo < agora; pode mudar quando a EA04 for validada. " +
                    "Acessível também ao perfil VISUALIZADOR."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista retornada (vazia se não houver atraso)"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente")
    })
    @GetMapping("/overdue")
    public ResponseEntity<List<OverdueLoanDTO>> listOverdueLoans() {
        log.info("Requisição GET /api/loans/overdue");

        return ResponseEntity.ok(loanService.findOverdueLoans());
    }

    @Operation(
            summary = "Registrar devolução (RF04)",
            description = "Devolve uma quantidade de unidades de um empréstimo (as mais antigas ainda " +
                    "emprestadas). O empréstimo passa a 'partial' se ainda restarem unidades emprestadas, " +
                    "ou 'returned' se todas as unidades já tiverem voltado. O equipamento EMPRESTADO volta a " +
                    "DISPONIVEL assim que sobra ao menos uma unidade livre, mesmo em devolução parcial."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Devolução registrada com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados obrigatórios ausentes ou inválidos (ex.: foto)"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente"),
            @ApiResponse(responseCode = "404", description = "Empréstimo não encontrado"),
            @ApiResponse(responseCode = "409", description = "Empréstimo já devolvido ou quantidade maior que a emprestada")
    })
    @PatchMapping("/{id}/return")
    public ResponseEntity<LoanReturnResponseDTO> registerReturn(
            @PathVariable
            @Parameter(description = "ID do empréstimo", example = "1")
            Long id,
            @Valid @RequestBody LoanReturnRequestDTO request,
            Principal principal) {

        log.info("Requisição PATCH /api/loans/{}/return - quantidade={}", id, request.getQuantity());

        LoanReturnResponseDTO response = loanService.registerReturn(id, request, principal.getName());

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Editar empréstimo em andamento (tela 17)",
            description = "Prorroga a previsão de devolução, troca o professor responsável e atualiza as " +
                    "observações de um empréstimo ainda não totalmente devolvido. Não altera equipamento, " +
                    "aluno ou quantidade."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Empréstimo atualizado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados obrigatórios ausentes ou inválidos"),
            @ApiResponse(responseCode = "401", description = "Não autorizado - Token JWT inválido ou ausente"),
            @ApiResponse(responseCode = "404", description = "Empréstimo ou professor não encontrado"),
            @ApiResponse(responseCode = "409", description = "Empréstimo já devolvido")
    })
    @PatchMapping("/{id}")
    public ResponseEntity<LoanUpdateResponseDTO> updateLoan(
            @PathVariable
            @Parameter(description = "ID do empréstimo", example = "1")
            Long id,
            @Valid @RequestBody LoanUpdateRequestDTO request) {

        log.info("Requisição PATCH /api/loans/{} - professorId={}", id, request.getProfessorId());

        LoanUpdateResponseDTO response = loanService.updateLoan(id, request);

        return ResponseEntity.ok(response);
    }
}
