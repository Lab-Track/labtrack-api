-- Perfil de acesso (EA05 / TASK-LAB-040): cada usuário tem login próprio e um papel.
-- TECNICO: acesso completo. VISUALIZADOR: só consulta os empréstimos em andamento e em atraso.
ALTER TABLE technician
    ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'TECNICO'
        CONSTRAINT technician_role_check CHECK (role IN ('TECNICO', 'VISUALIZADOR'));
