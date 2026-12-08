package com.labtrack.labtrack.model;

/**
 * Papel de acesso do usuário (tabela technician). Os nomes em português são o contrato com o
 * front-end (devolvidos no login) e o valor persistido em technician.role (EnumType.STRING).
 *
 * TECNICO tem acesso completo; VISUALIZADOR só consulta os empréstimos em andamento e em atraso (EA05).
 */
public enum UserRole {
    TECNICO,
    VISUALIZADOR
}
