package dev.foundry.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String name,
        String frontendBaseUrl,
        Mail mail,
        Security security
) {
    public record Mail(String from) {
    }

    public record Security(
            String rememberMeKey,
            int rememberMeValiditySeconds,
            int loginFailureLimit,
            Duration loginFailureTtl,
            Duration tokenExpiration,
            int credentialsExpiredDays
    ) {
    }
}
