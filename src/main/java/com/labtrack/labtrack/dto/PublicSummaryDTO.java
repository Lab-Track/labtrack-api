package com.labtrack.labtrack.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Contagens agregadas do laboratório exibidas na tela de login. Não traz nenhum dado pessoal,
 * por isso pode ser servido sem autenticação.
 */
@Schema(description = "Resumo público do laboratório (apenas contagens)")
public record PublicSummaryDTO(
        @Schema(description = "Equipamentos cadastrados", example = "128")
        long totalEquipment,
        @Schema(description = "Empréstimos em andamento (ainda não devolvidos)", example = "36")
        long activeLoans,
        @Schema(description = "Empréstimos em atraso (mesma regra da RN05/RF10)", example = "3")
        long overdueLoans) {
}
