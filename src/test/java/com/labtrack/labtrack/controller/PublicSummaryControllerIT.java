package com.labtrack.labtrack.controller;

import com.labtrack.labtrack.repository.EquipmentRepository;
import com.labtrack.labtrack.repository.LoanRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PublicSummaryControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Autowired
    private LoanRepository loanRepository;

    @Test
    void getSummaryReturns200WithoutToken() throws Exception {
        mockMvc.perform(get("/api/public/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEquipment").isNumber())
                .andExpect(jsonPath("$.activeLoans").isNumber())
                .andExpect(jsonPath("$.overdueLoans").isNumber());
    }

    @Test
    void getSummaryReturnsCurrentCounts() throws Exception {
        mockMvc.perform(get("/api/public/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEquipment").value(equipmentRepository.count()))
                .andExpect(jsonPath("$.activeLoans").value(loanRepository.countActiveLoans()))
                .andExpect(jsonPath("$.overdueLoans").value(
                        loanRepository.findOverdueLoans(LocalDateTime.now()).size()));
    }

    @Test
    void otherEndpointsStillRequireToken() throws Exception {
        mockMvc.perform(get("/api/equipment"))
                .andExpect(status().isUnauthorized());
    }
}
