package com.labtrack.labtrack.repository;

import com.labtrack.labtrack.model.EquipmentStatus;
import com.labtrack.labtrack.model.EquipmentUnit;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EquipmentUnitRepository extends JpaRepository<EquipmentUnit, Long> {

    List<EquipmentUnit> findByEquipmentIdOrderByUnitNumber(Long equipmentId);

    long countByEquipmentIdAndStatus(Long equipmentId, EquipmentStatus status);

    Optional<EquipmentUnit> findTopByEquipmentIdOrderByUnitNumberDesc(Long equipmentId);

    List<EquipmentUnit> findByEquipmentIdAndStatusOrderByUnitNumberDesc(Long equipmentId, EquipmentStatus status);

    // Trava as unidades livres (ordenadas por unit_number) enquanto um empréstimo reserva algumas
    // delas, pra duas requisições simultâneas não reservarem a mesma unidade.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM EquipmentUnit u WHERE u.equipment.id = :equipmentId AND u.status = :status "
            + "ORDER BY u.unitNumber")
    List<EquipmentUnit> findByEquipmentIdAndStatusForUpdate(
            @Param("equipmentId") Long equipmentId, @Param("status") EquipmentStatus status);
}
