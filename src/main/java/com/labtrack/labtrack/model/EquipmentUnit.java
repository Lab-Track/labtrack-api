package com.labtrack.labtrack.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Uma unidade física de um {@link Equipment} (ex.: "ferro de solda nº 2 de 2"). O status
 * (DISPONIVEL/EMPRESTADO/MANUTENCAO/DANIFICADO/INATIVO) vive aqui, por unidade — Equipment.currentStatus
 * passou a ser um agregado derivado (ver EquipmentService.recomputeAggregateStatus), não a fonte
 * de verdade, pra permitir que só 1 de N unidades idênticas saia de uso sem afetar as demais.
 */
@Entity
@Table(name = "equipment_unit")
@Getter
@Setter
@NoArgsConstructor
public class EquipmentUnit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @Column(name = "unit_number", nullable = false)
    private Integer unitNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EquipmentStatus status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
