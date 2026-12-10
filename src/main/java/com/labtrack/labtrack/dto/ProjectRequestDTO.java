package com.labtrack.labtrack.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "DTO para requisição de cadastro e edição de projeto")
public class ProjectRequestDTO {

    @JsonProperty("nome")
    @NotBlank(message = "Nome do projeto é obrigatório")
    @Size(max = 255, message = "Nome do projeto deve ter no máximo 255 caracteres")
    @Schema(description = "Nome do projeto (único, sem diferenciar maiúsculas)", example = "Sensores IoT")
    private String name;

    @JsonProperty("professorId")
    @NotNull(message = "Professor responsável é obrigatório")
    @Schema(description = "ID do professor responsável pelo projeto", example = "1")
    private Long professorId;
}
