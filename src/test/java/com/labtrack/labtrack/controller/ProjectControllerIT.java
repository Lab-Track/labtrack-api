package com.labtrack.labtrack.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.labtrack.labtrack.dto.LoginRequest;
import com.labtrack.labtrack.dto.LoginResponse;
import com.labtrack.labtrack.dto.ProjectRequestDTO;
import com.labtrack.labtrack.model.Equipment;
import com.labtrack.labtrack.model.EquipmentStatus;
import com.labtrack.labtrack.model.Professor;
import com.labtrack.labtrack.model.Project;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @PersistenceContext
    private EntityManager entityManager;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private String jwtToken;

    @BeforeEach
    void authenticate() throws Exception {
        LoginRequest request = new LoginRequest("tecnico.teste", "Senha@123");

        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn()
                .getResponse()
                .getContentAsString();

        jwtToken = objectMapper.readValue(response, LoginResponse.class).token();
    }

    @Test
    void getProjectsReturns200WithProjectAndProfessorName() throws Exception {
        Professor professor = new Professor();
        professor.setName("Carlos Lima");
        professor.setEmail("carlos.lima." + System.nanoTime() + "@labtrack.local");
        entityManager.persist(professor);

        Project project = new Project();
        project.setName("Sensores IoT " + System.nanoTime());
        project.setProfessor(professor);
        entityManager.persist(project);
        entityManager.flush();

        mockMvc.perform(get("/api/projects")
                        .header("Authorization", "Bearer " + jwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + project.getId() + ")].professorResponsavel")
                        .value("Carlos Lima"));
    }

    @Test
    void getProjectsReturns401_WhenNoTokenProvided() throws Exception {
        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createdProjectAppearsInListing() throws Exception {
        Professor professor = persistProfessor("Simone Azevedo");
        String name = "SparkIMP " + System.nanoTime();

        mockMvc.perform(postProject("  " + name + " ", professor.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nome").value(name))
                .andExpect(jsonPath("$.professorId").value(professor.getId()))
                .andExpect(jsonPath("$.professorResponsavel").value("Simone Azevedo"));

        mockMvc.perform(get("/api/projects").header("Authorization", "Bearer " + jwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nome == '" + name + "')]").isNotEmpty());
    }

    @Test
    void createReturns409_WhenNameDiffersOnlyByCaseAndSpaces() throws Exception {
        Professor professor = persistProfessor("Simone Azevedo");
        Project existing = persistProject("SparkIMP " + System.nanoTime(), professor);

        mockMvc.perform(postProject(" " + existing.getName().toLowerCase() + " ", professor.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Projeto já cadastrado"));
    }

    @Test
    void createReturns409_WhenOnlyTheUniqueIndexCatchesTheDuplicate() throws Exception {
        Professor professor = persistProfessor("Simone Azevedo");
        String name = "SparkIMP " + System.nanoTime();
        // Gravado fora do service (sem trim): existsByNameIgnoreCase não acha, só o índice da V14.
        persistProject(name + "  ", professor);

        mockMvc.perform(postProject(name, professor.getId()))
                .andExpect(status().isConflict());
    }

    @Test
    void createReturns404_WhenProfessorDoesNotExist() throws Exception {
        mockMvc.perform(postProject("SparkIMP " + System.nanoTime(), Long.MAX_VALUE))
                .andExpect(status().isNotFound());
    }

    @Test
    void createReturns400_WhenPayloadIsInvalid() throws Exception {
        mockMvc.perform(postProject(" ", null))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createReturns401_WhenNoTokenProvided() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getByIdReturnsProject_Or404() throws Exception {
        Project project = persistProject("SparkIMP " + System.nanoTime(), persistProfessor("Simone Azevedo"));

        mockMvc.perform(get("/api/projects/" + project.getId())
                        .header("Authorization", "Bearer " + jwtToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value(project.getName()));
        mockMvc.perform(get("/api/projects/" + Long.MAX_VALUE)
                        .header("Authorization", "Bearer " + jwtToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateChangesOwnNameCaseAndProfessor() throws Exception {
        Project project = persistProject("SparkIMP " + System.nanoTime(), persistProfessor("Simone Azevedo"));
        Professor newProfessor = persistProfessor("Carlos Lima");
        String newName = project.getName().toUpperCase();

        mockMvc.perform(putProject(project.getId(), newName, newProfessor.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value(newName))
                .andExpect(jsonPath("$.professorResponsavel").value("Carlos Lima"));
    }

    @Test
    void updateReturns409_WhenNameBelongsToAnotherProject() throws Exception {
        Professor professor = persistProfessor("Simone Azevedo");
        Project project = persistProject("SparkIMP " + System.nanoTime(), professor);
        Project other = persistProject("Sensores IoT " + System.nanoTime(), professor);

        mockMvc.perform(putProject(project.getId(), other.getName().toUpperCase(), professor.getId()))
                .andExpect(status().isConflict());
    }

    @Test
    void deleteReturns204_WhenProjectHasNoEquipment() throws Exception {
        Project project = persistProject("SparkIMP " + System.nanoTime(), persistProfessor("Simone Azevedo"));

        mockMvc.perform(delete("/api/projects/" + project.getId())
                        .header("Authorization", "Bearer " + jwtToken))
                .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();
        assertThat(entityManager.find(Project.class, project.getId())).isNull();
    }

    @Test
    void deleteReturns409_WhenProjectHasEquipment() throws Exception {
        Project project = persistProject("SparkIMP " + System.nanoTime(), persistProfessor("Simone Azevedo"));
        Equipment equipment = new Equipment();
        equipment.setName("ESP32");
        equipment.setIdentificationPhoto("esp32.jpg");
        equipment.setCode("PROJ-IT-" + System.nanoTime());
        equipment.setCurrentStatus(EquipmentStatus.DISPONIVEL);
        equipment.setCategory("Microcontroladores");
        equipment.setLaboratory("LABORATORIO");
        equipment.setQuantity(1);
        equipment.setProject(project);
        entityManager.persist(equipment);
        entityManager.flush();

        mockMvc.perform(delete("/api/projects/" + project.getId())
                        .header("Authorization", "Bearer " + jwtToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Exclusão não permitida"));
    }

    private Professor persistProfessor(String name) {
        Professor professor = new Professor();
        professor.setName(name);
        professor.setEmail("professor." + System.nanoTime() + "@labtrack.local");
        entityManager.persist(professor);
        return professor;
    }

    private Project persistProject(String name, Professor professor) {
        Project project = new Project();
        project.setName(name);
        project.setProfessor(professor);
        entityManager.persist(project);
        entityManager.flush();
        return project;
    }

    private MockHttpServletRequestBuilder postProject(String name, Long professorId) throws Exception {
        return withBody(post("/api/projects"), name, professorId);
    }

    private MockHttpServletRequestBuilder putProject(Long id, String name, Long professorId) throws Exception {
        return withBody(put("/api/projects/" + id), name, professorId);
    }

    private MockHttpServletRequestBuilder withBody(
            MockHttpServletRequestBuilder builder, String name, Long professorId) throws Exception {
        return builder
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ProjectRequestDTO(name, professorId)));
    }
}
