package com.labtrack.labtrack.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

@Entity
@Table(name = "loan_item")
@Getter
@Setter
@NoArgsConstructor
public class LoanItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loan_id", nullable = false)
    private Loan loan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    // Nullable: LoanItem de empréstimos criados antes da V10 (unidades por equipamento) não têm
    // uma unidade específica vinculada. Novos empréstimos sempre preenchem este campo.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_unit_id")
    private EquipmentUnit unit;

    @Column(name = "checkout_photo", nullable = false)
    private String checkoutPhoto;

    @Column(name = "checkout_condition", nullable = false)
    private String checkoutCondition;

    @Column(name = "item_status", nullable = false)
    private String itemStatus;
}
