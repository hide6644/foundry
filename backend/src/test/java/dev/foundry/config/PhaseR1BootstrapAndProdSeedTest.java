package dev.foundry.config;

import static org.assertj.core.api.Assertions.assertThat;

import dev.foundry.domain.Role;
import dev.foundry.domain.User;
import dev.foundry.repository.RoleRepository;
import dev.foundry.repository.UserRepository;
import dev.foundry.support.PostgresTestContainerConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {
        "spring.flyway.locations=classpath:db/migration",
        "app.bootstrap.admin-username=bootadmin",
        "app.bootstrap.admin-password=BootStrongPass123!",
        "app.bootstrap.admin-email=bootadmin@foundry.local"
})
@Import(PostgresTestContainerConfig.class)
@ActiveProfiles("test")
class PhaseR1BootstrapAndProdSeedTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void prodMigrationDoesNotSeedDevUsersAndBootstrapCreatesConfiguredAdmin() {
        assertThat(roleRepository.findAllByOrderByNameAsc())
                .extracting(Role::getName)
                .containsExactly(Role.ADMIN, Role.USER);

        assertThat(userRepository.findByUsername("administrator")).isEmpty();
        assertThat(userRepository.findByUsername("normaluser")).isEmpty();

        User bootstrapAdmin = userRepository.findByUsername("bootadmin").orElseThrow();
        assertThat(bootstrapAdmin.isEnabled()).isTrue();
        assertThat(bootstrapAdmin.isAccountLocked()).isFalse();
        assertThat(bootstrapAdmin.getCredentialsExpiredDate()).isNull();
        assertThat(bootstrapAdmin.getEmail()).isEqualTo("bootadmin@foundry.local");
        assertThat(bootstrapAdmin.getRoles()).extracting(Role::getName).containsExactly(Role.ADMIN);
        assertThat(passwordEncoder.matches("BootStrongPass123!", bootstrapAdmin.getPassword())).isTrue();
    }
}
