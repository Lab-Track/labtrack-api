package com.labtrack.labtrack.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "DTO para editar um empréstimo em andamento (tela 17)")
public class LoanUpdateRequestDTO {

    @JsonProperty("professorId")
    @NotNull(message = "Professor responsável é obrigatório")
    @Schema(description = "Novo professor responsável pelo empréstimo", example = "1")
    private Long professorId;

    @JsonProperty("previsaoDevolucao")
    @NotNull(message = "Previsão de devolução é obrigatória")
    @Future(message = "Previsão de devolução deve estar no futuro")
    @Schema(description = "Nova previsão de devolução (prorrogação)", example = "2026-11-20T18:00:00")
    private LocalDateTime expectedReturnDate;

    @JsonProperty("observacoes")
    @Size(max = 1000, message = "Observações devem ter no máximo 1000 caracteres")
    @Schema(description = "Observações sobre o empréstimo (opcional)", example = "Prorrogado a pedido do professor")
    private String notes;
}
