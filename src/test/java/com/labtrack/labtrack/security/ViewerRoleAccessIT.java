package com.labtrack.labtrack.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.labtrack.labtrack.dto.LoginRequest;
import com.labtrack.labtrack.model.Technician;
import com.labtrack.labtrack.model.UserRole;
import com.labtrack.labtrack.repository.TechnicianRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Perfil VISUALIZADOR (EA05 / TASK-LAB-040): só consulta empréstimos em andamento e em atraso;
 * qualquer outra rota responde 403.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ViewerRoleAccessIT {

    private static final String VIEWER_LOGIN = "visualizador.it@labtrack.local";
    private static final String VIEWER_PASSWORD = "Viewer@123";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private TechnicianRepository technicianRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        Technician viewer = new Technician();
        viewer.setName("Visualizador IT");
        viewer.setLogin(VIEWER_LOGIN);
        viewer.setEmail(VIEWER_LOGIN);
        viewer.setPasswordHash(passwordEncoder.encode(VIEWER_PASSWORD));
        viewer.setRole(UserRole.VISUALIZADOR);
        technicianRepository.save(viewer);
    }

    private String loginAsViewer() throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest(VIEWER_LOGIN, VIEWER_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("VISUALIZADOR"))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(response).get("token").asText();
    }

    @Test
    void viewerCanListActiveAndOverdueLoans() throws Exception {
        String token = loginAsViewer();

        mockMvc.perform(get("/api/loans").header("Authorization", token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/loans/overdue").header("Authorization", token))
                .andExpect(status().isOk());
    }

    @Test
    void viewerReadingOtherResourcesReturnsForbidden() throws Exception {
        String token = loginAsViewer();

        mockMvc.perform(get("/api/equipment").header("Authorization", token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Forbidden"));
        mockMvc.perform(get("/api/students").header("Authorization", token))
                .andExpect(status().isForbidden());
    }

    @Test
    void viewerWritingReturnsForbidden() throws Exception {
        String token = loginAsViewer();

        mockMvc.perform(post("/api/loans").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/loans/1/return").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/loans/1").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/equipment/1").header("Authorization", token))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/projects").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/professors").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/technician").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }
}
