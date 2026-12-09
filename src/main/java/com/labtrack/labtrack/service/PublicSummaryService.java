package com.labtrack.labtrack.service;

import com.labtrack.labtrack.dto.PublicSummaryDTO;
import com.labtrack.labtrack.repository.EquipmentRepository;
import com.labtrack.labtrack.repository.LoanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PublicSummaryService {

    private final EquipmentRepository equipmentRepository;
    private final LoanRepository loanRepository;

    @Transactional(readOnly = true)
    public PublicSummaryDTO getSummary() {
        return new PublicSummaryDTO(
                equipmentRepository.count(),
                loanRepository.countActiveLoans(),
                loanRepository.countOverdueLoans(LocalDateTime.now()));
    }
}
