package dev.foundry.controller;

import dev.foundry.domain.User;
import dev.foundry.dto.request.AdminUserCreateRequest;
import dev.foundry.dto.request.AdminUserUpdateRequest;
import dev.foundry.dto.request.BulkDeleteUsersRequest;
import dev.foundry.dto.response.AuthUserResponse;
import dev.foundry.dto.response.BulkDeleteUsersResponse;
import dev.foundry.dto.response.PagedResponse;
import dev.foundry.dto.response.UserSummaryResponse;
import dev.foundry.security.FoundryUserDetails;
import dev.foundry.security.SessionAuthHelper;
import dev.foundry.service.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Locale;
import java.util.Objects;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
@Tag(name = "Admin Users", description = "Administrator user management endpoints")
public class AdminUserController {

    private final AdminUserService adminUserService;
    private final SessionAuthHelper sessionAuthHelper;

    public AdminUserController(
            AdminUserService adminUserService,
            SessionAuthHelper sessionAuthHelper
    ) {
        this.adminUserService = adminUserService;
        this.sessionAuthHelper = sessionAuthHelper;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Search and paginate users", operationId = "listAdminUsers")
    public PagedResponse<UserSummaryResponse> listUsers(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String email,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(defaultValue = "username,asc") String sort,
            @RequestParam(defaultValue = "db") String mode
    ) {
        return adminUserService.searchUsers(username, email, page, size, sort);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create a user as administrator", operationId = "createAdminUser")
    public ResponseEntity<AuthUserResponse> createUser(@Valid @RequestBody AdminUserCreateRequest request) {
        Locale locale = LocaleContextHolder.getLocale();
        AuthUserResponse created = adminUserService.createUser(request, locale);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get user detail by ID", operationId = "getAdminUser")
    public AuthUserResponse getUser(@PathVariable Long id) {
        return adminUserService.getUser(id);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update user as administrator", operationId = "updateAdminUser")
    public AuthUserResponse updateUser(
            @PathVariable Long id,
            @Valid @RequestBody AdminUserUpdateRequest updateRequest,
            @AuthenticationPrincipal FoundryUserDetails currentUser,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        Locale locale = LocaleContextHolder.getLocale();
        User updated = adminUserService.updateUser(id, updateRequest, locale);

        if (Objects.equals(currentUser.getId(), updated.getId())) {
            sessionAuthHelper.refreshAuthenticatedPrincipal(updated, request, response);
        }
        return AuthUserResponse.from(updated);
    }

    @PostMapping(value = "/bulk-delete", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Bulk soft-delete users", operationId = "bulkDeleteAdminUsers")
    public BulkDeleteUsersResponse bulkDeleteUsers(
            @Valid @RequestBody BulkDeleteUsersRequest deleteRequest,
            @AuthenticationPrincipal FoundryUserDetails currentUser,
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) {
        BulkDeleteUsersResponse result = adminUserService.deleteUsers(deleteRequest.userIds(), currentUser.getId());
        if (result.selfDeleted()) {
            sessionAuthHelper.invalidateCurrentSession(request, response, authentication);
        }
        return result;
    }
}
