package dev.foundry.controller;

import dev.foundry.dto.request.LoginRequest;
import dev.foundry.dto.request.PasswordRecoveryRequest;
import dev.foundry.dto.request.PasswordResetRequest;
import dev.foundry.dto.request.SignupRequest;
import dev.foundry.dto.request.SignupVerifyRequest;
import dev.foundry.dto.response.AuthUserResponse;
import dev.foundry.dto.response.CsrfTokenResponse;
import dev.foundry.dto.response.MessageResponse;
import dev.foundry.dto.response.TokenValidationResponse;
import dev.foundry.security.ActiveUserTracker;
import dev.foundry.security.FoundryRememberMeServices;
import dev.foundry.security.FoundryUserDetails;
import dev.foundry.security.LoginLockoutService;
import dev.foundry.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Auth", description = "Authentication, signup, and password recovery endpoints")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final FoundryRememberMeServices rememberMeServices;
    private final LoginLockoutService loginLockoutService;
    private final ActiveUserTracker activeUserTracker;
    private final AuthService authService;
    private final MessageSource messageSource;

    public AuthController(
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository,
            FoundryRememberMeServices rememberMeServices,
            LoginLockoutService loginLockoutService,
            ActiveUserTracker activeUserTracker,
            AuthService authService,
            MessageSource messageSource
    ) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.rememberMeServices = rememberMeServices;
        this.loginLockoutService = loginLockoutService;
        this.activeUserTracker = activeUserTracker;
        this.authService = authService;
        this.messageSource = messageSource;
    }

    @GetMapping(value = "/csrf", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Issue CSRF token cookie", operationId = "getCsrfToken")
    public CsrfTokenResponse csrf(CsrfToken csrfToken) {
        return new CsrfTokenResponse(
                csrfToken.getToken(),
                csrfToken.getHeaderName(),
                csrfToken.getParameterName()
        );
    }

    @PostMapping(value = "/login", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Authenticate with username and password", operationId = "login")
    public AuthUserResponse login(
            @Valid @RequestBody LoginRequest loginRequest,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(
                            loginRequest.username().trim(),
                            loginRequest.password()
                    )
            );
        } catch (BadCredentialsException ex) {
            loginLockoutService.recordFailure(loginRequest.username());
            throw ex;
        }

        FoundryUserDetails userDetails = (FoundryUserDetails) authentication.getPrincipal();
        loginLockoutService.clearFailures(userDetails.getUsername());
        loginLockoutService.clearLockoutOnSuccess(userDetails.getId());

        HttpSession session = establishAuthenticatedSession(authentication, request, response);
        activeUserTracker.recordLogin(session.getId(), userDetails);

        if (loginRequest.rememberMe()) {
            HttpServletRequest rememberMeRequest = new RememberMeParameterRequestWrapper(request);
            rememberMeServices.loginSuccess(rememberMeRequest, response, authentication);
        }

        return authService.getCurrentUser(userDetails.getId());
    }

    @PostMapping(value = "/logout")
    @Operation(summary = "Log out current session", operationId = "logout")
    public ResponseEntity<Void> logout(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            activeUserTracker.removeSession(session.getId());
            session.invalidate();
        }
        rememberMeServices.logout(request, response, authentication);
        SecurityContextHolder.clearContext();
        return ResponseEntity.noContent().build();
    }

    @GetMapping(value = "/me", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get currently authenticated user", operationId = "getCurrentUser")
    public AuthUserResponse me(@AuthenticationPrincipal FoundryUserDetails userDetails) {
        return authService.getCurrentUser(userDetails.getId());
    }

    @PostMapping(value = "/signup", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Register a new user (provisional)", operationId = "signup")
    public ResponseEntity<MessageResponse> signup(@Valid @RequestBody SignupRequest signupRequest) {
        Locale locale = LocaleContextHolder.getLocale();
        authService.signup(signupRequest, locale);
        String message = messageSource.getMessage(
                "signupForm.provisional.message",
                null,
                "Your temporary registration is complete.",
                locale
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(new MessageResponse(message));
    }

    @PostMapping(value = "/signup/verify", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Verify signup token and activate account", operationId = "verifySignup")
    public AuthUserResponse verifySignup(
            @Valid @RequestBody SignupVerifyRequest verifyRequest,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        FoundryUserDetails userDetails = authService.verifySignup(verifyRequest);
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                userDetails,
                null,
                userDetails.getAuthorities()
        );
        HttpSession session = establishAuthenticatedSession(authentication, request, response);
        activeUserTracker.recordLogin(session.getId(), userDetails);
        return authService.getCurrentUser(userDetails.getId());
    }

    @PostMapping(value = "/password-recovery", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Request password recovery email", operationId = "requestPasswordRecovery")
    public ResponseEntity<MessageResponse> requestPasswordRecovery(
            @Valid @RequestBody PasswordRecoveryRequest recoveryRequest
    ) {
        Locale locale = LocaleContextHolder.getLocale();
        authService.requestPasswordRecovery(recoveryRequest, locale);
        String message = messageSource.getMessage(
                "passwordForm.recoveryToken.sent",
                null,
                "If an account exists for that username, a password reset link was sent.",
                locale
        );
        return ResponseEntity.accepted().body(new MessageResponse(message));
    }

    @GetMapping(value = "/password-reset/validate", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Validate password reset token", operationId = "validatePasswordResetToken")
    public TokenValidationResponse validatePasswordResetToken(
            @RequestParam String username,
            @RequestParam String token
    ) {
        authService.validatePasswordResetToken(username, token);
        return new TokenValidationResponse(true);
    }

    @PostMapping(value = "/password-reset", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Reset password using one-time token", operationId = "resetPassword")
    public MessageResponse resetPassword(@Valid @RequestBody PasswordResetRequest resetRequest) {
        Locale locale = LocaleContextHolder.getLocale();
        authService.resetPassword(resetRequest, locale);
        String message = messageSource.getMessage(
                "passwordForm.updated",
                null,
                "Your password has been updated successfully.",
                locale
        );
        return new MessageResponse(message);
    }

    private HttpSession establishAuthenticatedSession(
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        return request.getSession(false) != null ? request.getSession(false) : session;
    }

    private static final class RememberMeParameterRequestWrapper extends HttpServletRequestWrapper {

        private RememberMeParameterRequestWrapper(HttpServletRequest request) {
            super(request);
        }

        @Override
        public String getParameter(String name) {
            if ("remember-me".equals(name)) {
                return "true";
            }
            return super.getParameter(name);
        }
    }
}
