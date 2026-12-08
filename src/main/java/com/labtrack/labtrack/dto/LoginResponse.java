package com.labtrack.labtrack.dto;

import com.labtrack.labtrack.model.UserRole;

import java.time.Instant;

/**
 * @param role papel do usuário logado, para o front decidir quais telas mostrar (VISUALIZADOR só vê empréstimos).
 */
public record LoginResponse(String token, Instant expiresAt, UserRole role) {
}
