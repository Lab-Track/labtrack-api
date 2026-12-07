package com.labtrack.labtrack.repository;

import com.labtrack.labtrack.model.LoanReturn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LoanReturnRepository extends JpaRepository<LoanReturn, Long> {

    @Query("SELECT lr FROM LoanReturn lr " +
            "JOIN FETCH lr.loanItem li " +
            "JOIN FETCH li.loan l " +
            "JOIN FETCH l.student " +
            "JOIN FETCH l.responsibleProfessor " +
            "WHERE li.equipment.id = :equipmentId")
    List<LoanReturn> findByEquipmentId(@Param("equipmentId") Long equipmentId);

    @Query("SELECT lr FROM LoanReturn lr " +
            "JOIN FETCH lr.loanItem li " +
            "JOIN FETCH li.equipment " +
            "JOIN FETCH li.loan l " +
            "JOIN FETCH l.responsibleProfessor " +
            "WHERE l.student.registrationNumber = :registrationNumber")
    List<LoanReturn> findByStudentRegistrationNumber(
            @Param("registrationNumber") String registrationNumber);

    // Exclusão de aluno (RF18): remove as devoluções dos empréstimos já concluídos do aluno antes
    // de apagar os loan_item/loan correspondentes (ver StudentService.deleteStudent).
    @Modifying
    @Query("DELETE FROM LoanReturn lr WHERE lr.loanItem.loan.student.id = :studentId")
    void deleteByStudentId(@Param("studentId") Long studentId);
}