package dev.foundry.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.rememberme.InvalidCookieException;
import org.springframework.security.web.authentication.rememberme.PersistentTokenBasedRememberMeServices;

public class FoundryRememberMeServices extends PersistentTokenBasedRememberMeServices {

    private static final Logger log = LoggerFactory.getLogger(FoundryRememberMeServices.class);

    private final FoundryPersistentTokenRepository tokenRepository;

    public FoundryRememberMeServices(
            String key,
            UserDetailsService userDetailsService,
            FoundryPersistentTokenRepository tokenRepository
    ) {
        super(key, userDetailsService, tokenRepository);
        this.tokenRepository = tokenRepository;
    }

    public void issueRememberMeCookie(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) {
        onLoginSuccess(request, response, authentication);
    }

    @Override
    public void logout(HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
        String rememberMeCookie = extractRememberMeCookie(request);
        cancelCookie(request, response);
        if (rememberMeCookie == null || rememberMeCookie.isEmpty()) {
            return;
        }
        try {
            String[] tokens = decodeCookie(rememberMeCookie);
            if (tokens.length == 2 && !tokens[0].isBlank()) {
                tokenRepository.removeTokenBySeries(tokens[0]);
            }
        } catch (InvalidCookieException ex) {
            log.debug("Ignoring invalid remember-me cookie during logout", ex);
        }
    }
}
