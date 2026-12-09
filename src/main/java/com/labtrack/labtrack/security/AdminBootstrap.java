package com.labtrack.labtrack.security;

import com.labtrack.labtrack.model.Technician;
import com.labtrack.labtrack.model.UserRole;
import com.labtrack.labtrack.repository.TechnicianRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cria o primeiro técnico (perfil {@link UserRole#TECNICO}) quando o banco ainda não tem nenhum.
 * <p>
 * Em produção não existe o técnico de teste dos seeds, então sem isso ninguém conseguiria fazer
 * login para cadastrar os demais usuários. Os dados vêm de {@code ADMIN_LOGIN} (e-mail, usado
 * também como login, igual ao cadastro de técnicos) e {@code ADMIN_PASSWORD}. Se a tabela já tiver
 * algum técnico, ou se as variáveis não estiverem definidas, não faz nada.
 */
@Slf4j
@Component
public class AdminBootstrap implements ApplicationRunner {

    private final TechnicianRepository technicianRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminLogin;
    private final String adminPassword;
    private final String adminName;

    public AdminBootstrap(
            TechnicianRepository technicianRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.login:}") String adminLogin,
            @Value("${app.admin.password:}") String adminPassword,
            @Value("${app.admin.name:Administrador}") String adminName) {
        this.technicianRepository = technicianRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminLogin = adminLogin;
        this.adminPassword = adminPassword;
        this.adminName = adminName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (technicianRepository.count() > 0) {
            log.info("Técnicos já cadastrados; administrador inicial não será criado");
            return;
        }

        if (adminLogin == null || adminLogin.isBlank() || adminPassword == null || adminPassword.isBlank()) {
            log.warn("Nenhum técnico cadastrado e ADMIN_LOGIN/ADMIN_PASSWORD não definidos; "
                    + "ninguém conseguirá fazer login");
            return;
        }

        Technician admin = new Technician();
        admin.setName(adminName);
        admin.setLogin(adminLogin);
        admin.setEmail(adminLogin);
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setRole(UserRole.TECNICO);

        Technician saved = technicianRepository.save(admin);

        log.info("Administrador inicial criado com id: {}, login: {}", saved.getId(), saved.getLogin());
    }
}
