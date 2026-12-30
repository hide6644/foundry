package dev.foundry.config;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String name,
        String frontendBaseUrl,
        Mail mail,
        Security security,
        Bootstrap bootstrap
) {
    public record Mail(
            String from,
            int maxAttempts,
            Duration retryDelay
    ) {
        public Mail {
            if (maxAttempts <= 0) {
                maxAttempts = 3;
            }
            if (retryDelay == null || retryDelay.isNegative()) {
                retryDelay = Duration.ofSeconds(1);
            }
        }
    }

    public record Security(
            String rememberMeKey,
            int rememberMeValiditySeconds,
            int loginFailureLimit,
            Duration loginFailureTtl,
            Duration lockoutDuration,
            Duration tokenExpiration,
            int credentialsExpiredDays,
            int passwordMinLength
    ) {
        public Instant nextCredentialsExpiredDate() {
            return credentialsExpiredDays > 0
                    ? Instant.now().plus(credentialsExpiredDays, ChronoUnit.DAYS)
                    : null;
        }
    }

    public record Bootstrap(
            String adminUsername,
            String adminPassword,
            String adminEmail
    ) {
    }
}
