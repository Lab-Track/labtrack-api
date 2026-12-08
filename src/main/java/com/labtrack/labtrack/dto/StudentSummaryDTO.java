package com.labtrack.labtrack.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Resumo de um aluno, usado na listagem de alunos")
public class StudentSummaryDTO {

    @Schema(description = "ID do aluno", example = "1")
    private Long id;

    @Schema(description = "Nome do aluno", example = "Ana Souza")
    private String name;

    @Schema(description = "Matrícula do aluno", example = "2021001")
    private String registrationNumber;

    @Schema(description = "E-mail do aluno", example = "ana.souza@aluno.ifpe.edu.br")
    private String email;

    @Schema(description = "Telefone do aluno", example = "(81) 99876-5432")
    private String phone;

    @Schema(description = "Taxa de confiabilidade do aluno (RN07)", example = "96.00")
    private BigDecimal reliabilityRate;

    @Schema(description = "Professor responsável pelo empréstimo mais recente do aluno, " +
            "ou nulo se o aluno nunca pegou um equipamento emprestado", example = "Marcos Andrade")
    private String professorName;

    @Schema(description = "Se o aluno tem algum empréstimo em atraso no momento (RN05)", example = "false")
    private boolean overdue;

    @Schema(description = "Data de cadastro do aluno", example = "2026-05-02T09:40:00")
    private LocalDateTime registrationDate;
}
