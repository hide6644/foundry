package dev.foundry.security;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class ActiveUserTracker {

    private static final Logger log = LoggerFactory.getLogger(ActiveUserTracker.class);
    public static final String ACTIVE_USERS_KEY = "auth:active-users";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final String sessionNamespace;

    public ActiveUserTracker(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            @Value("${spring.session.redis.namespace:spring:session}") String sessionNamespace
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.sessionNamespace = sessionNamespace;
    }

    public void recordLogin(String sessionId, FoundryUserDetails user) {
        if (sessionId == null || sessionId.isBlank() || user == null) {
            return;
        }
        ActiveUserEntry entry = new ActiveUserEntry(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                Instant.now()
        );
        try {
            String json = objectMapper.writeValueAsString(entry);
            redisTemplate.opsForHash().put(ACTIVE_USERS_KEY, sessionId, json);
        } catch (Exception ex) {
            log.warn("Failed to record active user session {}: {}", sessionId, ex.getMessage());
        }
    }

    public void removeSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        try {
            redisTemplate.opsForHash().delete(ACTIVE_USERS_KEY, sessionId);
        } catch (Exception ex) {
            log.warn("Failed to remove active user session {}: {}", sessionId, ex.getMessage());
        }
    }

    public void removeUsers(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        Set<Long> targetIds = userIds.stream()
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        if (targetIds.isEmpty()) {
            return;
        }
        try {
            Map<Object, Object> entries = redisTemplate.opsForHash().entries(ACTIVE_USERS_KEY);
            List<Object> keysToDelete = new ArrayList<>();
            for (Map.Entry<Object, Object> mapEntry : entries.entrySet()) {
                if (mapEntry.getValue() instanceof String json) {
                    try {
                        ActiveUserEntry entry = objectMapper.readValue(json, ActiveUserEntry.class);
                        if (targetIds.contains(entry.userId())) {
                            keysToDelete.add(mapEntry.getKey());
                        }
                    } catch (Exception ex) {
                        log.warn("Failed to deserialize active user entry during removal: {}", ex.getMessage());
                    }
                }
            }
            if (!keysToDelete.isEmpty()) {
                redisTemplate.opsForHash().delete(ACTIVE_USERS_KEY, keysToDelete.toArray());
            }
        } catch (Exception ex) {
            log.warn("Failed to remove active users {}: {}", targetIds, ex.getMessage());
        }
    }

    public List<ActiveUserEntry> getActiveUsers() {
        try {
            Map<Object, Object> entries = redisTemplate.opsForHash().entries(ACTIVE_USERS_KEY);
            if (entries.isEmpty()) {
                return List.of();
            }
            List<Object> staleKeys = new ArrayList<>();
            Map<String, ActiveUserEntry> deduplicated = new LinkedHashMap<>();

            for (Map.Entry<Object, Object> mapEntry : entries.entrySet()) {
                Object sessionIdObj = mapEntry.getKey();
                if (!(mapEntry.getValue() instanceof String json)) {
                    staleKeys.add(sessionIdObj);
                    continue;
                }
                ActiveUserEntry entry;
                try {
                    entry = objectMapper.readValue(json, ActiveUserEntry.class);
                } catch (Exception ex) {
                    log.warn("Failed to deserialize active user entry: {}", ex.getMessage());
                    staleKeys.add(sessionIdObj);
                    continue;
                }

                String sessionId = String.valueOf(sessionIdObj);
                if (!sessionExists(sessionId)) {
                    staleKeys.add(sessionIdObj);
                    continue;
                }
                deduplicated.putIfAbsent(entry.username(), entry);
            }

            if (!staleKeys.isEmpty()) {
                redisTemplate.opsForHash().delete(ACTIVE_USERS_KEY, staleKeys.toArray());
            }
            return List.copyOf(deduplicated.values());
        } catch (Exception ex) {
            log.warn("Failed to read active users from Redis: {}", ex.getMessage());
            return List.of();
        }
    }

    private boolean sessionExists(String sessionId) {
        Boolean exists = redisTemplate.hasKey(sessionNamespace + ":sessions:" + sessionId);
        return Boolean.TRUE.equals(exists);
    }

    public record ActiveUserEntry(Long userId, String username, String email, Instant loginAt) {
    }
}
