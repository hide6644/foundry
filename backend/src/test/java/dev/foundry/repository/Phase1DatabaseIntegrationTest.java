package dev.foundry.repository;

import static org.assertj.core.api.Assertions.assertThat;

import dev.foundry.domain.AuthToken;
import dev.foundry.domain.AuthTokenType;
import dev.foundry.domain.Role;
import dev.foundry.domain.User;
import dev.foundry.support.PostgresTestContainerConfig;
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(PostgresTestContainerConfig.class)
@ActiveProfiles("test")
@Transactional
class Phase1DatabaseIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private AuthTokenRepository authTokenRepository;

    @Autowired
    private Validator validator;

    @Autowired
    private EntityManager entityManager;

    @Test
    void seedDataIsAppliedByFlyway() {
        List<Role> roles = roleRepository.findAllByOrderByNameAsc();
        assertThat(roles).extracting(Role::getName).containsExactly(Role.ADMIN, Role.USER);

        User admin = userRepository.findByUsername("administrator").orElseThrow();
        assertThat(admin.getId()).isEqualTo(-1L);
        assertThat(admin.getEmail()).isEqualTo("admin@foo.bar");
        assertThat(admin.isEnabled()).isTrue();
        assertThat(admin.isAccountLocked()).isFalse();
        assertThat(admin.getVersion()).isEqualTo(0L);
        assertThat(admin.getRoles()).extracting(Role::getName).containsExactly(Role.ADMIN);

        User normalUser = userRepository.findByUsername("normaluser").orElseThrow();
        assertThat(normalUser.getId()).isEqualTo(-2L);
        assertThat(normalUser.getEmail()).isEqualTo("user@foo.bar");
        assertThat(normalUser.isEnabled()).isTrue();
        assertThat(normalUser.getRoles()).extracting(Role::getName).containsExactly(Role.USER);
    }

    @Test
    void roleNameSupports64CharactersAndRejects65Characters() {
        String name64 = "R".repeat(64);
        Role validRole = new Role(name64, "Role with maximum 64-character name");

        Set<ConstraintViolation<Role>> validViolations = validator.validate(validRole);
        assertThat(validViolations).isEmpty();

        roleRepository.saveAndFlush(validRole);
        entityManager.clear();

        Role reloaded = roleRepository.findById(name64).orElseThrow();
        assertThat(reloaded.getName()).hasSize(64);
        assertThat(reloaded.getDescription()).isEqualTo("Role with maximum 64-character name");

        Role invalidRole = new Role("R".repeat(65), "Too long role name");
        Set<ConstraintViolation<Role>> invalidViolations = validator.validate(invalidRole);
        assertThat(invalidViolations)
                .extracting(v -> v.getPropertyPath().toString())
                .contains("name");
    }

    @Test
    void auditingFieldsArePopulatedOnCreateAndUpdatedOnModify() {
        Role userRole = roleRepository.findById(Role.USER).orElseThrow();
        User user = new User("audituser", "{bcrypt}initial-hash", "Audit", "User", "audit@example.com");
        user.setEnabled(true);
        user.addRole(userRole);

        User saved = userRepository.saveAndFlush(user);
        entityManager.clear();

        User created = userRepository.findById(saved.getId()).orElseThrow();
        assertThat(created.getCreateUser()).isEqualTo("system");
        assertThat(created.getCreateDate()).isNotNull();
        assertThat(created.getUpdateUser()).isEqualTo("system");
        assertThat(created.getUpdateDate()).isNotNull();
        assertThat(created.getVersion()).isEqualTo(0L);

        Instant originalCreateDate = created.getCreateDate();
        Instant originalUpdateDate = created.getUpdateDate();

        created.setFirstName("UpdatedAudit");
        userRepository.saveAndFlush(created);
        entityManager.clear();

        User updated = userRepository.findById(saved.getId()).orElseThrow();
        assertThat(updated.getCreateUser()).isEqualTo("system");
        assertThat(updated.getCreateDate()).isEqualTo(originalCreateDate);
        assertThat(updated.getUpdateUser()).isEqualTo("system");
        assertThat(updated.getUpdateDate()).isAfterOrEqualTo(originalUpdateDate);
        assertThat(updated.getVersion()).isEqualTo(1L);
    }

    @Test
    void authTokenQueriesAndUserDeleteCascadeWorkWithForeignKeys() {
        Role userRole = roleRepository.findById(Role.USER).orElseThrow();
        User user = new User("cascadeuser", "{bcrypt}hash", "Cascade", "User", "cascade@example.com");
        user.addRole(userRole);
        user = userRepository.saveAndFlush(user);

        Instant now = Instant.now();
        AuthToken activeToken = authTokenRepository.saveAndFlush(
                new AuthToken(user, AuthTokenType.SIGNUP, "1".repeat(64), now.plus(1, ChronoUnit.HOURS))
        );
        AuthToken expiredToken = authTokenRepository.saveAndFlush(
                new AuthToken(user, AuthTokenType.PASSWORD_RESET, "2".repeat(64), now.minus(1, ChronoUnit.HOURS))
        );
        AuthToken usedToken = new AuthToken(user, AuthTokenType.SIGNUP, "3".repeat(64), now.plus(1, ChronoUnit.HOURS));
        usedToken.markUsed(now);
        authTokenRepository.saveAndFlush(usedToken);

        assertThat(authTokenRepository.findByTokenHashAndTokenType("1".repeat(64), AuthTokenType.SIGNUP))
                .contains(activeToken);
        assertThat(authTokenRepository.findByTokenHashAndTokenType("1".repeat(64), AuthTokenType.PASSWORD_RESET))
                .isEmpty();
        assertThat(authTokenRepository.findByUserIdAndTokenTypeAndUsedAtIsNull(user.getId(), AuthTokenType.SIGNUP))
                .extracting(AuthToken::getId)
                .containsExactly(activeToken.getId());

        long deletedExpired = authTokenRepository.deleteByExpiresAtBefore(now);
        assertThat(deletedExpired).isEqualTo(1L);
        entityManager.flush();
        entityManager.clear();

        assertThat(authTokenRepository.findById(expiredToken.getId())).isEmpty();
        assertThat(authTokenRepository.findById(activeToken.getId())).isPresent();

        Long userId = user.getId();
        userRepository.deleteById(userId);
        entityManager.flush();
        entityManager.clear();

        assertThat(userRepository.findById(userId)).isEmpty();
        assertThat(authTokenRepository.findById(activeToken.getId())).isEmpty();
        assertThat(roleRepository.findById(Role.USER)).isPresent();
    }

    @Test
    void repositoryMethodsAndSpecificationsFilterAndEscapeCorrectly() {
        User alice = userRepository.saveAndFlush(
                new User("alice_01", "{bcrypt}alice-hash", "Alice", "Smith", "alice_01@example.com")
        );
        userRepository.saveAndFlush(
                new User("alicex01", "{bcrypt}alicex-hash", "AliceX", "Smith", "alicex01@example.com")
        );
        userRepository.saveAndFlush(
                new User("bobsmith", "{bcrypt}bob-hash", "Bob", "Smith", "bob@example.com")
        );
        entityManager.clear();

        assertThat(userRepository.findByUsernameIgnoreCase("ADMINISTRATOR"))
                .map(User::getId)
                .contains(-1L);
        assertThat(userRepository.existsByUsernameIgnoreCase("ALICE_01")).isTrue();
        assertThat(userRepository.existsByEmailIgnoreCase("ALICE_01@EXAMPLE.COM")).isTrue();
        assertThat(userRepository.existsByEmailIgnoreCaseAndIdNot("alice_01@example.com", alice.getId())).isFalse();
        assertThat(userRepository.existsByEmailIgnoreCaseAndIdNot("admin@foo.bar", alice.getId())).isTrue();
        assertThat(userRepository.findPasswordById(alice.getId())).contains("{bcrypt}alice-hash");

        Page<User> escaped = userRepository.findAll(
                UserSpecifications.withFilters("alice_", "example.com"),
                PageRequest.of(0, 5, Sort.by(Sort.Direction.ASC, "username"))
        );
        assertThat(escaped.getContent()).extracting(User::getUsername).containsExactly("alice_01");

        Page<User> allOrdered = userRepository.findAll(
                UserSpecifications.withFilters(null, ""),
                PageRequest.of(0, 5, Sort.by(Sort.Direction.ASC, "username"))
        );
        assertThat(allOrdered.getTotalElements()).isEqualTo(5L);
        assertThat(allOrdered.getContent())
                .extracting(User::getUsername)
                .containsExactly("administrator", "alice_01", "alicex01", "bobsmith", "normaluser");
    }
}
