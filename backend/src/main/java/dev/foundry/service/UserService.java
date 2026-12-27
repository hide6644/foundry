package dev.foundry.service;

import dev.foundry.domain.User;
import dev.foundry.dto.request.SelfProfileUpdateRequest;
import dev.foundry.dto.response.FieldErrorDetail;
import dev.foundry.exception.ApiValidationException;
import dev.foundry.exception.OptimisticLockConflictException;
import dev.foundry.exception.ResourceNotFoundException;
import dev.foundry.repository.UserRepository;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final MessageSource messageSource;

    public UserService(UserRepository userRepository, MessageSource messageSource) {
        this.userRepository = userRepository;
        this.messageSource = messageSource;
    }

    @Transactional
    public User updateSelfProfile(Long currentUserId, SelfProfileUpdateRequest request, Locale locale) {
        User user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("errors.notFound"));

        if (!Objects.equals(user.getVersion(), request.version())) {
            throw new OptimisticLockConflictException("errors.conflict");
        }

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(normalizedEmail, currentUserId)) {
            String validationMessage = messageSource.getMessage("errors.validation", null, "Validation failed.", locale);
            String alreadyInUse = locale.getLanguage().equals(Locale.JAPANESE.getLanguage())
                    ? "既に使われています。"
                    : "already in use";
            throw new ApiValidationException(
                    validationMessage,
                    List.of(new FieldErrorDetail("email", "UNIQUE_KEY", alreadyInUse))
            );
        }

        user.setFirstName(request.firstName().trim());
        user.setLastName(trimToNull(request.lastName()));
        user.setEmail(normalizedEmail);
        return userRepository.saveAndFlush(user);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
