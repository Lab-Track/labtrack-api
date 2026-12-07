-- Tela 17 (Editar empréstimo em andamento) permite anotar observações sobre um empréstimo
-- aberto (ex.: motivo da prorrogação), separado do estado de retirada/devolução por item.
ALTER TABLE loan ADD COLUMN notes VARCHAR(1000);
