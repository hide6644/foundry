package dev.foundry.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;

class UserDomainTest {

    @Test
    void accountStatusChecksReflectLockAndExpiration() {
        Instant now = Instant.parse("2026-12-27T02:00:00Z");
        User user = new User("SampleUser", "{bcrypt}secret-hash", "First", "Last", "sample@example.com");

        assertThat(user.isAccountNonLocked()).isTrue();
        assertThat(user.isAccountNonExpired(now)).isTrue();
        assertThat(user.isCredentialsNonExpired(now)).isTrue();

        user.setAccountLocked(true);
        user.setAccountExpiredDate(now.minusSeconds(1));
        user.setCredentialsExpiredDate(now.minusSeconds(1));

        assertThat(user.isAccountNonLocked()).isFalse();
        assertThat(user.isAccountNonExpired(now)).isFalse();
        assertThat(user.isCredentialsNonExpired(now)).isFalse();

        user.setAccountExpiredDate(now);
        user.setCredentialsExpiredDate(now.plus(1, ChronoUnit.DAYS));

        assertThat(user.isAccountNonExpired(now)).isTrue();
        assertThat(user.isCredentialsNonExpired(now)).isTrue();

        // Timed lockout (REF-03)
        user.setAccountLocked(false);
        user.setLockedUntil(now.plus(15, ChronoUnit.MINUTES));
        assertThat(user.isAccountNonLocked(now)).isFalse();

        user.setLockedUntil(now);
        assertThat(user.isAccountNonLocked(now)).isTrue();

        user.setLockedUntil(now.minusSeconds(1));
        assertThat(user.isAccountNonLocked(now)).isTrue();
    }

    @Test
    void normalizeUsernameTrimsAndLowercasesAndToStringOmitsPassword() {
        User user = new User("  MixEdUser ", "{bcrypt}very-secret", "First", null, "mix@example.com");
        user.normalizeUsername();

        assertThat(user.getUsername()).isEqualTo("mixeduser");
        assertThat(User.normalizeUsername(null)).isNull();
        assertThat(user.toString()).doesNotContain("very-secret").doesNotContain("password");
    }

    @Test
    void authTokenLifecycleChecksExpiryAndUsage() {
        Instant now = Instant.parse("2026-12-27T02:00:00Z");
        User user = new User("tokenuser", "{bcrypt}hash", "Token", "User", "token@example.com");
        AuthToken token = new AuthToken(user, AuthTokenType.PASSWORD_RESET, "a".repeat(64), now.plus(1, ChronoUnit.HOURS));

        assertThat(token.isExpired(now)).isFalse();
        assertThat(token.isUsed()).isFalse();
        assertThat(token.isUsable(now)).isTrue();

        assertThat(token.isExpired(now.plus(2, ChronoUnit.HOURS))).isTrue();
        assertThat(token.isUsable(now.plus(2, ChronoUnit.HOURS))).isFalse();

        token.markUsed(now);
        assertThat(token.isUsed()).isTrue();
        assertThat(token.getUsedAt()).isEqualTo(now);
        assertThat(token.isUsable(now)).isFalse();
    }
}
