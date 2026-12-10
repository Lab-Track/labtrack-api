package com.labtrack.labtrack.repository;

import com.labtrack.labtrack.model.Professor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProfessorRepository extends JpaRepository<Professor, Long> {

    boolean existsByEmailIgnoreCase(String email);
}
