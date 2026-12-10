package com.labtrack.labtrack.repository;

import com.labtrack.labtrack.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    @Query("SELECT p FROM Project p JOIN FETCH p.professor")
    List<Project> findAllWithProfessor();

    @Query("SELECT p FROM Project p JOIN FETCH p.professor WHERE p.id = :id")
    Optional<Project> findByIdWithProfessor(@Param("id") Long id);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
