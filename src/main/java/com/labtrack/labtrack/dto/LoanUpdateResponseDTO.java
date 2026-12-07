package com.labtrack.labtrack.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "DTO de resposta da edição de um empréstimo em andamento")
public class LoanUpdateResponseDTO {

    @Schema(description = "ID do empréstimo", example = "1")
    private Long loanId;

    @Schema(description = "ID do professor responsável", example = "1")
    private Long professorId;

    @Schema(description = "Nome do professor responsável", example = "Carlos Lima")
    private String professorName;

    @Schema(description = "Previsão de devolução vigente, já considerando a prorrogação",
            example = "2026-11-20T18:00:00")
    private LocalDateTime expectedReturnDate;

    @Schema(description = "Observações sobre o empréstimo", example = "Prorrogado a pedido do professor")
    private String notes;

    @Schema(description = "Status do empréstimo", example = "in_progress")
    private String loanStatus;
}
