package com.labtrack.labtrack.repository;

import com.labtrack.labtrack.model.LoanItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LoanItemRepository extends JpaRepository<LoanItem, Long> {

    @Query("SELECT li FROM LoanItem li " +
            "JOIN FETCH li.loan l " +
            "JOIN FETCH l.student " +
            "JOIN FETCH l.responsibleProfessor " +
            "WHERE li.equipment.id = :equipmentId")
    List<LoanItem> findByEquipmentId(@Param("equipmentId") Long equipmentId);

    @Query("SELECT li FROM LoanItem li " +
            "JOIN FETCH li.loan l " +
            "JOIN FETCH li.equipment " +
            "JOIN FETCH l.responsibleProfessor " +
            "WHERE l.student.registrationNumber = :registrationNumber")
    List<LoanItem> findByStudentRegistrationNumber(
            @Param("registrationNumber") String registrationNumber);

    long countByEquipmentIdAndItemStatus(Long equipmentId, String itemStatus);

    boolean existsByEquipmentId(Long equipmentId);

    boolean existsByEquipmentIdAndItemStatus(Long equipmentId, String itemStatus);

    // Ordenado por id: devolução parcial sempre libera as mesmas unidades primeiro,
    // de forma determinística, quando a quantidade devolvida é menor que a emprestada.
    List<LoanItem> findByLoanIdAndItemStatusOrderById(Long loanId, String itemStatus);

    boolean existsByLoanIdAndItemStatus(Long loanId, String itemStatus);

    // Exclusão de aluno (RF18): remove os itens dos empréstimos já concluídos do aluno antes de
    // apagar o loan correspondente (ver StudentService.deleteStudent).
    @Modifying
    @Query("DELETE FROM LoanItem li WHERE li.loan.student.id = :studentId")
    void deleteByStudentId(@Param("studentId") Long studentId);
}