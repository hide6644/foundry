package dev.foundry.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.foundry.domain.AuthToken;
import dev.foundry.domain.AuthTokenType;
import dev.foundry.domain.User;
import dev.foundry.exception.InvalidTokenException;
import dev.foundry.repository.AuthTokenRepository;
import dev.foundry.repository.UserRepository;
import dev.foundry.support.PostgresTestContainerConfig;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(PostgresTestContainerConfig.class)
@ActiveProfiles("test")
@Transactional
class AuthTokenServiceTest {

    @Autowired
    private AuthTokenService authTokenService;

    @Autowired
    private AuthTokenRepository authTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void issuesUrlSafeTokenStoredAsSha256HashAndEnforcesSingleUse() {
        User user = userRepository.saveAndFlush(
                new User("tokentest1", "{bcrypt}hash", "Token", "Test", "tokentest1@example.com")
        );

        String rawToken = authTokenService.issueToken(user, AuthTokenType.SIGNUP);
        assertThat(rawToken).matches("^[A-Za-z0-9_-]{43}$");

        String expectedHash = AuthTokenService.sha256Hex(rawToken);
        assertThat(expectedHash).hasSize(64).isNotEqualTo(rawToken);
        assertThat(authTokenRepository.findByTokenHashAndTokenType(expectedHash, AuthTokenType.SIGNUP)).isPresent();

        User consumed = authTokenService.consumeToken("tokentest1", rawToken, AuthTokenType.SIGNUP);
        assertThat(consumed.getId()).isEqualTo(user.getId());

        assertThatThrownBy(() -> authTokenService.validateToken("tokentest1", rawToken, AuthTokenType.SIGNUP))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void rejectsEmptyBlankWrongUserAndExpiredTokens() {
        User user = userRepository.saveAndFlush(
                new User("tokentest2", "{bcrypt}hash", "Token", "Test", "tokentest2@example.com")
        );
        String validToken = authTokenService.issueToken(user, AuthTokenType.PASSWORD_RESET);

        assertThatThrownBy(() -> authTokenService.validateToken("tokentest2", null, AuthTokenType.PASSWORD_RESET))
                .isInstanceOf(InvalidTokenException.class);
        assertThatThrownBy(() -> authTokenService.validateToken("tokentest2", "", AuthTokenType.PASSWORD_RESET))
                .isInstanceOf(InvalidTokenException.class);
        assertThatThrownBy(() -> authTokenService.validateToken("tokentest2", "   ", AuthTokenType.PASSWORD_RESET))
                .isInstanceOf(InvalidTokenException.class);
        assertThatThrownBy(() -> authTokenService.validateToken("otheruser", validToken, AuthTokenType.PASSWORD_RESET))
                .isInstanceOf(InvalidTokenException.class);

        authTokenRepository.saveAndFlush(
                new AuthToken(user, AuthTokenType.PASSWORD_RESET, AuthTokenService.sha256Hex("expired-raw-token"),
                        Instant.now().minus(1, ChronoUnit.MINUTES))
        );
        assertThatThrownBy(() -> authTokenService.validateToken("tokentest2", "expired-raw-token", AuthTokenType.PASSWORD_RESET))
                .isInstanceOf(InvalidTokenException.class);
    }
}
