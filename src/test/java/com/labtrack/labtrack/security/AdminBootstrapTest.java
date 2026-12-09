package com.labtrack.labtrack.security;

import com.labtrack.labtrack.model.Technician;
import com.labtrack.labtrack.model.UserRole;
import com.labtrack.labtrack.repository.TechnicianRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapTest {

    @Mock
    private TechnicianRepository technicianRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void shouldCreateAdmin_WhenNoTechnicianExistsAndCredentialsAreSet() {
        // Arrange
        AdminBootstrap bootstrap = new AdminBootstrap(
                technicianRepository, passwordEncoder, "admin@lab.com", "senha-forte", "Administrador");
        when(technicianRepository.count()).thenReturn(0L);
        when(passwordEncoder.encode("senha-forte")).thenReturn("hashed-senha-forte");
        when(technicianRepository.save(any(Technician.class))).thenAnswer(invocation -> {
            Technician saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        // Act
        bootstrap.run(null);

        // Assert
        ArgumentCaptor<Technician> captor = ArgumentCaptor.forClass(Technician.class);
        verify(technicianRepository).save(captor.capture());
        Technician admin = captor.getValue();
        assertThat(admin.getLogin()).isEqualTo("admin@lab.com");
        assertThat(admin.getEmail()).isEqualTo("admin@lab.com");
        assertThat(admin.getName()).isEqualTo("Administrador");
        assertThat(admin.getPasswordHash()).isEqualTo("hashed-senha-forte");
        assertThat(admin.getRole()).isEqualTo(UserRole.TECNICO);
    }

    @Test
    void shouldNotCreateAdmin_WhenTechniciansAlreadyExist() {
        // Arrange
        AdminBootstrap bootstrap = new AdminBootstrap(
                technicianRepository, passwordEncoder, "admin@lab.com", "senha-forte", "Administrador");
        when(technicianRepository.count()).thenReturn(3L);

        // Act
        bootstrap.run(null);

        // Assert
        verify(technicianRepository, never()).save(any(Technician.class));
    }

    @Test
    void shouldNotCreateAdmin_WhenCredentialsAreMissing() {
        // Arrange
        AdminBootstrap bootstrap = new AdminBootstrap(
                technicianRepository, passwordEncoder, "", "", "Administrador");
        when(technicianRepository.count()).thenReturn(0L);

        // Act
        bootstrap.run(null);

        // Assert
        verify(technicianRepository, never()).save(any(Technician.class));
    }
}
