package com.labtrack.labtrack.exception;

public class EquipmentUnitNotFoundException extends RuntimeException {

    public EquipmentUnitNotFoundException(Long equipmentId, Long unitId) {
        super("Unidade " + unitId + " não encontrada para o equipamento " + equipmentId);
    }
}
