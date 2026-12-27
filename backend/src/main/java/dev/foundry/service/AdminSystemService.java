package dev.foundry.service;

import dev.foundry.dto.response.ActiveUserResponse;
import dev.foundry.dto.response.ActiveUsersResponse;
import dev.foundry.dto.response.RoleOptionResponse;
import dev.foundry.repository.RoleRepository;
import dev.foundry.security.ActiveUserTracker;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminSystemService {

    private final RoleRepository roleRepository;
    private final ActiveUserTracker activeUserTracker;
    private final AtomicReference<List<RoleOptionResponse>> cachedRoles = new AtomicReference<>();

    public AdminSystemService(RoleRepository roleRepository, ActiveUserTracker activeUserTracker) {
        this.roleRepository = roleRepository;
        this.activeUserTracker = activeUserTracker;
    }

    @Transactional(readOnly = true)
    public List<RoleOptionResponse> getRoles() {
        List<RoleOptionResponse> roles = cachedRoles.get();
        if (roles == null) {
            return reloadRoles();
        }
        return roles;
    }

    @Transactional(readOnly = true)
    public List<RoleOptionResponse> reloadRoles() {
        List<RoleOptionResponse> reloaded = roleRepository.findAllByOrderByNameAsc().stream()
                .map(role -> new RoleOptionResponse(role.getName(), role.getDescription()))
                .toList();
        cachedRoles.set(reloaded);
        return reloaded;
    }

    public ActiveUsersResponse getActiveUsers() {
        List<ActiveUserResponse> users = activeUserTracker.getActiveUsers().stream()
                .map(entry -> new ActiveUserResponse(entry.username(), entry.email()))
                .toList();
        return new ActiveUsersResponse(users.size(), users);
    }
}
