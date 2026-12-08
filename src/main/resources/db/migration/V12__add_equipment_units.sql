-- Cada equipamento passa a ter uma unidade física por item de `quantity`, com status próprio.
-- equipment.current_status deixa de ser a fonte de verdade do status e passa a ser um agregado
-- recalculado a partir das unidades (ver EquipmentService.recomputeAggregateStatus).
CREATE TABLE equipment_unit (
    id BIGSERIAL PRIMARY KEY,
    equipment_id BIGINT NOT NULL REFERENCES equipment(id) ON DELETE CASCADE,
    unit_number INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT now(),
    UNIQUE (equipment_id, unit_number)
);

ALTER TABLE loan_item ADD COLUMN equipment_unit_id BIGINT REFERENCES equipment_unit(id);

-- Backfill: gera `quantity` unidades por equipamento existente. As primeiras N (N = quantas
-- unidades estão com loan_item.item_status='loaned' hoje) nascem EMPRESTADO; o restante herda o
-- current_status do equipamento quando ele já estava MANUTENCAO/DANIFICADO/INATIVO (equipamentos
-- assim hoje têm 100% das unidades nesse estado, já que o status valia pra linha inteira), senão
-- DISPONIVEL.
INSERT INTO equipment_unit (equipment_id, unit_number, status, created_at)
SELECT
    e.id,
    gs.unit_number,
    CASE
        WHEN gs.unit_number <= loaned.quantity THEN 'EMPRESTADO'
        WHEN e.current_status IN ('MANUTENCAO', 'DANIFICADO', 'INATIVO') THEN e.current_status
        ELSE 'DISPONIVEL'
    END,
    now()
FROM equipment e
CROSS JOIN LATERAL generate_series(1, e.quantity) AS gs(unit_number)
LEFT JOIN LATERAL (
    SELECT COUNT(*) AS quantity FROM loan_item li
    WHERE li.equipment_id = e.id AND li.item_status = 'loaned'
) loaned ON true;

-- Vincula cada loan_item 'loaned' já existente à unidade EMPRESTADO correspondente (mesma posição
-- relativa: o loan_item mais antigo de um equipamento pega a unidade de menor unit_number).
WITH ranked_items AS (
    SELECT id, equipment_id, ROW_NUMBER() OVER (PARTITION BY equipment_id ORDER BY id) AS rn
    FROM loan_item
    WHERE item_status = 'loaned'
),
ranked_units AS (
    SELECT id, equipment_id, ROW_NUMBER() OVER (PARTITION BY equipment_id ORDER BY unit_number) AS rn
    FROM equipment_unit
    WHERE status = 'EMPRESTADO'
)
UPDATE loan_item li
SET equipment_unit_id = ru.id
FROM ranked_items ri
JOIN ranked_units ru ON ru.equipment_id = ri.equipment_id AND ru.rn = ri.rn
WHERE li.id = ri.id;
