package dev.foundry.config;

import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorProvider")
public class JpaAuditingConfig {

    private static final String SYSTEM_AUDITOR = "system";
    private static final int MAX_AUDITOR_LENGTH = 32;

    @Bean
    public AuditorAware<String> auditorProvider() {
        return () -> {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null
                    || !authentication.isAuthenticated()
                    || authentication instanceof AnonymousAuthenticationToken) {
                return Optional.of(SYSTEM_AUDITOR);
            }
            String name = authentication.getName();
            if (name == null || name.isBlank()) {
                return Optional.of(SYSTEM_AUDITOR);
            }
            return Optional.of(name.length() > MAX_AUDITOR_LENGTH ? name.substring(0, MAX_AUDITOR_LENGTH) : name);
        };
    }
}
