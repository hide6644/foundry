package dev.foundry.security;

import dev.foundry.config.AppProperties;
import dev.foundry.domain.User;
import dev.foundry.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginLockoutService {

    private static final Logger log = LoggerFactory.getLogger(LoginLockoutService.class);
    private static final String KEY_PREFIX = "auth:login-fail:";

    private final StringRedisTemplate redisTemplate;
    private final UserRepository userRepository;
    private final AppProperties appProperties;

    public LoginLockoutService(
            StringRedisTemplate redisTemplate,
            UserRepository userRepository,
            AppProperties appProperties
    ) {
        this.redisTemplate = redisTemplate;
        this.userRepository = userRepository;
        this.appProperties = appProperties;
    }

    @Transactional
    public void recordFailure(String rawUsername) {
        String normalized = User.normalizeUsername(rawUsername);
        if (normalized == null || normalized.isEmpty()) {
            return;
        }
        String key = KEY_PREFIX + normalized;
        Long count = redisTemplate.opsForValue().increment(key);
        Duration ttl = appProperties.security().loginFailureTtl();
        if (count != null && count == 1L && ttl != null) {
            redisTemplate.expire(key, ttl);
        }

        int limit = appProperties.security().loginFailureLimit();
        if (count != null && count >= limit) {
            Duration lockoutDuration = appProperties.security().lockoutDuration();
            Instant lockedUntil = Instant.now().plus(lockoutDuration);
            userRepository.findByUsernameIgnoreCase(normalized).ifPresentOrElse(
                    user -> {
                        user.setLockedUntil(lockedUntil);
                        userRepository.save(user);
                        log.info(
                                "Account temporarily locked until {} after {} consecutive failed login attempts: {}",
                                lockedUntil,
                                count,
                                normalized
                        );
                    },
                    () -> log.debug("Lockout threshold reached for non-existent user: {}", normalized)
            );
            redisTemplate.delete(key);
        }
    }

    public void clearFailures(String rawUsername) {
        String normalized = User.normalizeUsername(rawUsername);
        if (normalized == null || normalized.isEmpty()) {
            return;
        }
        redisTemplate.delete(KEY_PREFIX + normalized);
    }

    @Transactional
    public void clearLockoutOnSuccess(Long userId) {
        userRepository.findByIdAndDeletedAtIsNull(userId).ifPresent(user -> {
            if (user.getLockedUntil() != null) {
                user.setLockedUntil(null);
                userRepository.save(user);
            }
        });
    }
}
