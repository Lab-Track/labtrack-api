package com.labtrack.labtrack.dto;

import com.labtrack.labtrack.model.EquipmentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Uma unidade física de um equipamento, com seu próprio status")
public class EquipmentUnitDTO {

    @Schema(description = "ID da unidade", example = "1")
    private Long id;

    @Schema(description = "Número da unidade dentro do equipamento (1 a quantidade total)", example = "2")
    private Integer unitNumber;

    @Schema(description = "Status desta unidade", example = "DISPONIVEL")
    private EquipmentStatus status;
}
