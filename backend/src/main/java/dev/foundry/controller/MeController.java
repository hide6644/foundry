package dev.foundry.controller;

import dev.foundry.domain.User;
import dev.foundry.dto.request.PasswordChangeRequest;
import dev.foundry.dto.request.SelfProfileUpdateRequest;
import dev.foundry.dto.response.AuthUserResponse;
import dev.foundry.dto.response.MessageResponse;
import dev.foundry.security.FoundryUserDetails;
import dev.foundry.security.SessionAuthHelper;
import dev.foundry.service.AuthService;
import dev.foundry.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
@Tag(name = "Me", description = "Self-service endpoints for authenticated user")
public class MeController {

    private final AuthService authService;
    private final UserService userService;
    private final SessionAuthHelper sessionAuthHelper;
    private final MessageSource messageSource;

    public MeController(
            AuthService authService,
            UserService userService,
            SessionAuthHelper sessionAuthHelper,
            MessageSource messageSource
    ) {
        this.authService = authService;
        this.userService = userService;
        this.sessionAuthHelper = sessionAuthHelper;
        this.messageSource = messageSource;
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update current user profile", operationId = "updateMyProfile")
    public AuthUserResponse updateProfile(
            @AuthenticationPrincipal FoundryUserDetails userDetails,
            @Valid @RequestBody SelfProfileUpdateRequest updateRequest,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        Locale locale = LocaleContextHolder.getLocale();
        User updated = userService.updateSelfProfile(userDetails.getId(), updateRequest, locale);
        sessionAuthHelper.refreshAuthenticatedPrincipal(updated, request, response);
        return AuthUserResponse.from(updated);
    }

    @PutMapping(value = "/password", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Change current user password", operationId = "changePassword")
    public MessageResponse changePassword(
            @AuthenticationPrincipal FoundryUserDetails userDetails,
            @Valid @RequestBody PasswordChangeRequest request
    ) {
        authService.changePassword(userDetails.getId(), request);
        Locale locale = LocaleContextHolder.getLocale();
        String message = messageSource.getMessage(
                "passwordForm.updated",
                null,
                "Your password has been updated successfully.",
                locale
        );
        return new MessageResponse(message);
    }
}
