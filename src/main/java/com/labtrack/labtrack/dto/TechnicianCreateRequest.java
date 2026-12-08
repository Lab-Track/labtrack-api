package com.labtrack.labtrack.dto;

import com.labtrack.labtrack.model.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record TechnicianCreateRequest(
        @NotBlank String name,
        @NotBlank @Email String email,
        @NotBlank String password,
        @Schema(description = "Papel do usuário. Se omitido, TECNICO.", example = "VISUALIZADOR")
        UserRole role) {

    public TechnicianCreateRequest(String name, String email, String password) {
        this(name, email, password, null);
    }
}
