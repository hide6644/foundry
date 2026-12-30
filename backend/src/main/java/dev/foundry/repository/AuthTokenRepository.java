package dev.foundry.repository;

import dev.foundry.domain.AuthToken;
import dev.foundry.domain.AuthTokenType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthTokenRepository extends JpaRepository<AuthToken, Long> {

    Optional<AuthToken> findByTokenHashAndTokenType(String tokenHash, AuthTokenType tokenType);

    List<AuthToken> findByUserIdAndTokenTypeAndUsedAtIsNull(Long userId, AuthTokenType tokenType);

    @Modifying
    @Query("update AuthToken t set t.usedAt = :usedAt where t.user.id in :userIds and t.usedAt is null")
    int markUnusedTokensUsedByUserIds(@Param("userIds") Collection<Long> userIds, @Param("usedAt") Instant usedAt);

    long deleteByExpiresAtBefore(Instant cutoff);
}
