package com.labtrack.labtrack.service;

import com.labtrack.labtrack.dto.ProfessorCreateRequestDTO;
import com.labtrack.labtrack.dto.ProfessorResponseDTO;
import com.labtrack.labtrack.exception.DuplicateProfessorEmailException;
import com.labtrack.labtrack.model.Professor;
import com.labtrack.labtrack.repository.ProfessorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProfessorService {

    private final ProfessorRepository professorRepository;

    @Transactional(readOnly = true)
    public List<ProfessorResponseDTO> findAll() {
        log.info("Buscando todos os professores");
        return professorRepository.findAll(Sort.by("name")).stream()
                .map(this::mapToResponseDTO)
                .toList();
    }

    @Transactional
    public ProfessorResponseDTO create(ProfessorCreateRequestDTO request) {
        String email = request.getEmail().trim();
        log.info("Cadastrando professor com e-mail: {}", email);

        if (professorRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateProfessorEmailException(email);
        }

        Professor professor = new Professor();
        professor.setName(request.getName().trim());
        professor.setEmail(email);
        Professor saved = professorRepository.save(professor);

        log.info("Professor cadastrado com id: {}", saved.getId());

        return mapToResponseDTO(saved);
    }

    private ProfessorResponseDTO mapToResponseDTO(Professor professor) {
        return ProfessorResponseDTO.builder()
                .id(professor.getId())
                .name(professor.getName())
                .build();
    }
}
