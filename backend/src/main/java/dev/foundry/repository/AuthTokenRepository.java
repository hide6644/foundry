package dev.foundry.repository;

import dev.foundry.domain.AuthToken;
import dev.foundry.domain.AuthTokenType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthTokenRepository extends JpaRepository<AuthToken, Long> {

    Optional<AuthToken> findByTokenHashAndTokenType(String tokenHash, AuthTokenType tokenType);

    List<AuthToken> findByUserIdAndTokenTypeAndUsedAtIsNull(Long userId, AuthTokenType tokenType);

    long deleteByExpiresAtBefore(Instant cutoff);
}
