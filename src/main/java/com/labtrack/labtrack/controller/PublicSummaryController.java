package com.labtrack.labtrack.controller;

import com.labtrack.labtrack.dto.PublicSummaryDTO;
import com.labtrack.labtrack.service.PublicSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
@Tag(name = "Public", description = "Endpoints acessíveis sem autenticação")
public class PublicSummaryController {

    private final PublicSummaryService publicSummaryService;

    @Operation(
            summary = "Resumo do laboratório para a tela de login",
            description = "Retorna só contagens agregadas: equipamentos cadastrados, empréstimos em " +
                    "andamento e empréstimos em atraso. Não exige token."
    )
    @ApiResponse(responseCode = "200", description = "Resumo retornado com sucesso")
    @GetMapping("/summary")
    public ResponseEntity<PublicSummaryDTO> getSummary() {
        log.info("Requisição GET /api/public/summary");
        return ResponseEntity.ok(publicSummaryService.getSummary());
    }
}
