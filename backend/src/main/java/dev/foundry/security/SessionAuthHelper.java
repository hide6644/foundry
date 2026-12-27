package dev.foundry.security;

import dev.foundry.domain.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

@Component
public class SessionAuthHelper {

    private final SecurityContextRepository securityContextRepository;
    private final ActiveUserTracker activeUserTracker;
    private final FoundryRememberMeServices rememberMeServices;

    public SessionAuthHelper(
            SecurityContextRepository securityContextRepository,
            ActiveUserTracker activeUserTracker,
            FoundryRememberMeServices rememberMeServices
    ) {
        this.securityContextRepository = securityContextRepository;
        this.activeUserTracker = activeUserTracker;
        this.rememberMeServices = rememberMeServices;
    }

    public HttpSession establishSession(
            Authentication authentication,
            FoundryUserDetails userDetails,
            HttpServletRequest request,
            HttpServletResponse response,
            boolean rotateSessionId
    ) {
        HttpSession session = request.getSession(true);
        if (rotateSessionId) {
            request.changeSessionId();
        }
        saveSecurityContext(authentication, request, response);
        HttpSession activeSession = request.getSession(false);
        HttpSession resolved = activeSession != null ? activeSession : session;
        activeUserTracker.recordLogin(resolved.getId(), userDetails);
        return resolved;
    }

    public void refreshAuthenticatedPrincipal(
            User user,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        FoundryUserDetails updatedPrincipal = FoundryUserDetails.from(user);
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                updatedPrincipal,
                null,
                updatedPrincipal.getAuthorities()
        );
        saveSecurityContext(authentication, request, response);
        HttpSession session = request.getSession(false);
        if (session != null) {
            activeUserTracker.recordLogin(session.getId(), updatedPrincipal);
        }
    }

    public void invalidateCurrentSession(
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
    }

    private void saveSecurityContext(
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }
}
