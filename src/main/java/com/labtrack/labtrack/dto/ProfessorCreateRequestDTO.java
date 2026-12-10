package com.labtrack.labtrack.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "DTO para requisição de cadastro de professor")
public class ProfessorCreateRequestDTO {

    @JsonProperty("nome")
    @NotBlank(message = "Nome do professor é obrigatório")
    @Size(max = 255, message = "Nome do professor deve ter no máximo 255 caracteres")
    @Schema(description = "Nome do professor", example = "Carlos Lima")
    private String name;

    @JsonProperty("email")
    @NotBlank(message = "E-mail do professor é obrigatório")
    @Email(message = "E-mail do professor inválido")
    @Size(max = 255, message = "E-mail do professor deve ter no máximo 255 caracteres")
    @Schema(description = "E-mail do professor (único)", example = "carlos.lima@labtrack.local")
    private String email;
}
