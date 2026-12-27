package dev.foundry.security;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.core.session.SessionDestroyedEvent;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class ActiveUserTracker {

    private static final Logger log = LoggerFactory.getLogger(ActiveUserTracker.class);
    public static final String ACTIVE_USERS_KEY = "auth:active-users";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public ActiveUserTracker(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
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
        redisTemplate.opsForHash().delete(ACTIVE_USERS_KEY, sessionId);
    }

    public void removeUser(Long userId) {
        if (userId == null) {
            return;
        }
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(ACTIVE_USERS_KEY);
        for (Map.Entry<Object, Object> mapEntry : entries.entrySet()) {
            if (mapEntry.getValue() instanceof String json) {
                try {
                    ActiveUserEntry entry = objectMapper.readValue(json, ActiveUserEntry.class);
                    if (userId.equals(entry.userId())) {
                        redisTemplate.opsForHash().delete(ACTIVE_USERS_KEY, mapEntry.getKey());
                    }
                } catch (Exception ex) {
                    log.warn("Failed to deserialize active user entry during removal: {}", ex.getMessage());
                }
            }
        }
    }

    @EventListener
    public void onSessionDestroyed(SessionDestroyedEvent event) {
        removeSession(event.getId());
    }

    public List<ActiveUserEntry> getActiveUsers() {
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(ACTIVE_USERS_KEY);
        Map<String, ActiveUserEntry> deduplicated = new LinkedHashMap<>();
        for (Object value : entries.values()) {
            if (value instanceof String json) {
                try {
                    ActiveUserEntry entry = objectMapper.readValue(json, ActiveUserEntry.class);
                    deduplicated.putIfAbsent(entry.username(), entry);
                } catch (Exception ex) {
                    log.warn("Failed to deserialize active user entry: {}", ex.getMessage());
                }
            }
        }
        return List.copyOf(deduplicated.values());
    }

    public record ActiveUserEntry(Long userId, String username, String email, Instant loginAt) {
    }
}
