package dev.foundry.controller;

import dev.foundry.dto.response.ActiveUsersResponse;
import dev.foundry.dto.response.AdminSummaryResponse;
import dev.foundry.dto.response.MessageResponse;
import dev.foundry.dto.response.RoleOptionResponse;
import dev.foundry.service.AdminSystemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
@Tag(name = "Admin System", description = "Active users, roles, and master reload endpoints")
public class AdminSystemController {

    private final AdminSystemService adminSystemService;
    private final MessageSource messageSource;

    public AdminSystemController(AdminSystemService adminSystemService, MessageSource messageSource) {
        this.adminSystemService = adminSystemService;
        this.messageSource = messageSource;
    }

    @GetMapping(value = "/summary", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get admin dashboard summary metrics", operationId = "getAdminSummary")
    public AdminSummaryResponse getSummary() {
        return adminSystemService.getSummary();
    }

    @GetMapping(value = "/active-users", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get active online users", operationId = "getActiveUsers")
    public ActiveUsersResponse getActiveUsers() {
        return adminSystemService.getActiveUsers();
    }

    @GetMapping(value = "/roles", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "List available roles", operationId = "getRoles")
    public List<RoleOptionResponse> getRoles() {
        return adminSystemService.getRoles();
    }

    @Deprecated
    @PostMapping(value = "/reload", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Reload master options cache (deprecated: Redis TTL auto-refreshes)",
            operationId = "reloadMaster",
            deprecated = true
    )
    public MessageResponse reload() {
        adminSystemService.reloadRoles();
        Locale locale = LocaleContextHolder.getLocale();
        String message = messageSource.getMessage(
                "master.updated",
                null,
                "Reloading options completed successfully.",
                locale
        );
        return new MessageResponse(message);
    }
}
