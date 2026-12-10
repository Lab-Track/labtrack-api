package com.labtrack.labtrack.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.labtrack.labtrack.dto.LoginRequest;
import com.labtrack.labtrack.dto.LoginResponse;
import com.labtrack.labtrack.dto.ProfessorCreateRequestDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProfessorControllerIT {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private String jwtToken;

    @BeforeEach
    void authenticate() throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("tecnico.teste", "Senha@123"))))
                .andReturn().getResponse().getContentAsString();
        jwtToken = objectMapper.readValue(response, LoginResponse.class).token();
    }

    @Test
    void createReturns201_AndThen409ForSameEmailInDifferentCase() throws Exception {
        String email = "ana.pereira." + System.nanoTime() + "@labtrack.local";

        create("Ana Pereira", email)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Ana Pereira"));
        create("Ana P.", email.toUpperCase())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("E-mail já cadastrado"));
    }

    @Test
    void createReturns400_WhenPayloadIsInvalid() throws Exception {
        create(" ", "sem-arroba").andExpect(status().isBadRequest());
    }

    @Test
    void createReturns401_WhenNoTokenProvided() throws Exception {
        mockMvc.perform(post("/api/professors").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions create(String name, String email) throws Exception {
        return mockMvc.perform(post("/api/professors")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ProfessorCreateRequestDTO(name, email))));
    }
}
