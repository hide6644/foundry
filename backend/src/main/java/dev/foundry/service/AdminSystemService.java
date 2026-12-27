package dev.foundry.service;

import dev.foundry.dto.response.ActiveUserResponse;
import dev.foundry.dto.response.ActiveUsersResponse;
import dev.foundry.dto.response.AdminSummaryResponse;
import dev.foundry.dto.response.RoleOptionResponse;
import dev.foundry.repository.RoleRepository;
import dev.foundry.repository.UserRepository;
import dev.foundry.security.ActiveUserTracker;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class AdminSystemService {

    public static final String ROLES_CACHE_KEY = "master:roles";
    private static final Duration ROLES_CACHE_TTL = Duration.ofMinutes(5);
    private static final Logger log = LoggerFactory.getLogger(AdminSystemService.class);
    private static final TypeReference<List<RoleOptionResponse>> ROLE_LIST_TYPE = new TypeReference<>() {};

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final ActiveUserTracker activeUserTracker;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public AdminSystemService(
            RoleRepository roleRepository,
            UserRepository userRepository,
            ActiveUserTracker activeUserTracker,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper
    ) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.activeUserTracker = activeUserTracker;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<RoleOptionResponse> getRoles() {
        try {
            String cachedJson = redisTemplate.opsForValue().get(ROLES_CACHE_KEY);
            if (cachedJson != null && !cachedJson.isBlank()) {
                return objectMapper.readValue(cachedJson, ROLE_LIST_TYPE);
            }
        } catch (RuntimeException ex) {
            log.warn("Failed to read roles cache from Redis; falling back to DB", ex);
        }
        return reloadRoles();
    }

    @Transactional(readOnly = true)
    public List<RoleOptionResponse> reloadRoles() {
        List<RoleOptionResponse> reloaded = roleRepository.findAllByOrderByNameAsc().stream()
                .map(role -> new RoleOptionResponse(role.getName(), role.getDescription()))
                .toList();
        try {
            String json = objectMapper.writeValueAsString(reloaded);
            redisTemplate.opsForValue().set(ROLES_CACHE_KEY, json, ROLES_CACHE_TTL);
        } catch (RuntimeException ex) {
            log.warn("Failed to write roles cache to Redis", ex);
        }
        return reloaded;
    }

    public ActiveUsersResponse getActiveUsers() {
        List<ActiveUserResponse> users = activeUserTracker.getActiveUsers().stream()
                .map(entry -> new ActiveUserResponse(entry.username(), entry.email()))
                .toList();
        return new ActiveUsersResponse(users.size(), users);
    }

    @Transactional(readOnly = true)
    public AdminSummaryResponse getSummary() {
        Instant now = Instant.now();
        long totalUsers = userRepository.countByDeletedAtIsNull();
        long enabledUsers = userRepository.countByEnabledTrueAndDeletedAtIsNull();
        long disabledUsers = userRepository.countByEnabledFalseAndDeletedAtIsNull();
        long lockedUsers = userRepository.countLockedUsers(now);
        int activeUsers = activeUserTracker.getActiveUsers().size();
        return new AdminSummaryResponse(totalUsers, enabledUsers, disabledUsers, lockedUsers, activeUsers);
    }
}
