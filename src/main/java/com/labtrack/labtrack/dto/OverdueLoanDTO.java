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
@Schema(description = "Empréstimo com prazo de devolução vencido (RF10), com o contato do aluno para o alerta")
public class OverdueLoanDTO {

    @Schema(description = "ID do empréstimo", example = "1")
    private Long loanId;

    @Schema(description = "ID do equipamento ainda emprestado", example = "1")
    private Long equipmentId;

    @Schema(description = "Nome do equipamento ainda emprestado", example = "Multímetro Digital")
    private String equipmentName;

    @Schema(description = "Quantidade de unidades ainda não devolvidas", example = "2")
    private int quantity;

    @Schema(description = "Nome do aluno", example = "Ana Souza")
    private String studentName;

    @Schema(description = "Matrícula do aluno", example = "2021001")
    private String studentRegistrationNumber;

    @Schema(description = "E-mail do aluno", example = "ana.souza@aluno.ifma.edu.br")
    private String studentEmail;

    @Schema(description = "Telefone do aluno", example = "(98) 99999-0000")
    private String studentPhone;

    @Schema(description = "Nome do professor responsável", example = "Carlos Lima")
    private String professorName;

    @Schema(description = "Data de retirada", example = "2026-10-13T10:30:00")
    private LocalDateTime checkoutDate;

    @Schema(description = "Prazo de devolução vigente (prorrogado, se houver)", example = "2026-10-20T10:30:00")
    private LocalDateTime dueDate;

    @Schema(description = "Dias completos de atraso (0 se venceu há menos de 24h)", example = "3")
    private long daysOverdue;
}
