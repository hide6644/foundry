package dev.foundry.security;

import dev.foundry.config.AppProperties;
import dev.foundry.domain.AuthToken;
import dev.foundry.domain.AuthTokenType;
import dev.foundry.domain.User;
import dev.foundry.exception.InvalidTokenException;
import dev.foundry.repository.AuthTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthTokenService {

    private static final int TOKEN_BYTE_LENGTH = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AuthTokenRepository authTokenRepository;
    private final AppProperties appProperties;

    public AuthTokenService(AuthTokenRepository authTokenRepository, AppProperties appProperties) {
        this.authTokenRepository = authTokenRepository;
        this.appProperties = appProperties;
    }

    @Transactional
    public String issueToken(User user, AuthTokenType tokenType) {
        Instant now = Instant.now();
        List<AuthToken> unusedTokens = authTokenRepository.findByUserIdAndTokenTypeAndUsedAtIsNull(
                user.getId(),
                tokenType
        );
        for (AuthToken existing : unusedTokens) {
            existing.markUsed(now);
        }

        String rawToken = generateRawToken();
        String tokenHash = sha256Hex(rawToken);
        Instant expiresAt = now.plus(appProperties.security().tokenExpiration());
        authTokenRepository.save(new AuthToken(user, tokenType, tokenHash, expiresAt));
        return rawToken;
    }

    @Transactional(readOnly = true)
    public AuthToken validateToken(String username, String rawToken, AuthTokenType tokenType) {
        if (username == null || username.isBlank() || rawToken == null || rawToken.isBlank()) {
            throw new InvalidTokenException(invalidTokenKey(tokenType));
        }
        String normalizedUsername = User.normalizeUsername(username);
        String tokenHash = sha256Hex(rawToken.trim());
        Instant now = Instant.now();

        AuthToken token = authTokenRepository.findByTokenHashAndTokenType(tokenHash, tokenType)
                .orElseThrow(() -> new InvalidTokenException(invalidTokenKey(tokenType)));

        if (!token.isUsable(now)) {
            throw new InvalidTokenException(invalidTokenKey(tokenType));
        }
        if (token.getUser().isDeleted()) {
            throw new InvalidTokenException(invalidTokenKey(tokenType));
        }
        if (!token.getUser().getUsername().equalsIgnoreCase(normalizedUsername)) {
            throw new InvalidTokenException(invalidTokenKey(tokenType));
        }
        return token;
    }

    @Transactional
    public User consumeToken(String username, String rawToken, AuthTokenType tokenType) {
        AuthToken token = validateToken(username, rawToken, tokenType);
        token.markUsed(Instant.now());
        authTokenRepository.save(token);
        return token.getUser();
    }

    public static String sha256Hex(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }

    private String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTE_LENGTH];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String invalidTokenKey(AuthTokenType tokenType) {
        return tokenType == AuthTokenType.SIGNUP
                ? "signupForm.invalidToken"
                : "passwordForm.invalidToken";
    }
}
