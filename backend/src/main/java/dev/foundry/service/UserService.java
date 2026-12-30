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
        User user = userRepository.findByIdAndDeletedAtIsNull(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("errors.notFound"));

        if (!Objects.equals(user.getVersion(), request.version())) {
            throw new OptimisticLockConflictException("errors.conflict");
        }

        String normalizedEmail = User.normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(normalizedEmail, currentUserId)) {
            String alreadyInUse = messageSource.getMessage("errors.unique", null, "already in use", locale);
            throw new ApiValidationException(
                    List.of(new FieldErrorDetail("email", "UNIQUE_KEY", alreadyInUse))
            );
        }

        user.setFirstName(request.firstName().trim());
        user.setLastName(User.trimToNull(request.lastName()));
        user.setEmail(normalizedEmail);
        return userRepository.saveAndFlush(user);
    }
}
