package dev.foundry.security;

import dev.foundry.domain.Role;
import dev.foundry.domain.User;
import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class FoundryUserDetails implements UserDetails, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String username;
    private final String password;
    private final String firstName;
    private final String lastName;
    private final String email;
    private final boolean enabled;
    private final boolean accountLocked;
    private final Instant lockedUntil;
    private final Instant accountExpiredDate;
    private final Instant credentialsExpiredDate;
    private final Set<String> roles;

    public FoundryUserDetails(
            Long id,
            String username,
            String password,
            String firstName,
            String lastName,
            String email,
            boolean enabled,
            boolean accountLocked,
            Instant lockedUntil,
            Instant accountExpiredDate,
            Instant credentialsExpiredDate,
            Collection<String> roles
    ) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.enabled = enabled;
        this.accountLocked = accountLocked;
        this.lockedUntil = lockedUntil;
        this.accountExpiredDate = accountExpiredDate;
        this.credentialsExpiredDate = credentialsExpiredDate;
        this.roles = Collections.unmodifiableSet(new LinkedHashSet<>(roles));
    }

    public static FoundryUserDetails from(User user) {
        Set<String> roleNames = user.getRoles().stream()
                .map(Role::getName)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return new FoundryUserDetails(
                user.getId(),
                user.getUsername(),
                user.getPassword(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.isEnabled(),
                user.isAccountLocked(),
                user.getLockedUntil(),
                user.getAccountExpiredDate(),
                user.getCredentialsExpiredDate(),
                roleNames
        );
    }

    public Long getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getEmail() {
        return email;
    }

    public Set<String> getRoles() {
        return roles;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles.stream()
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return accountExpiredDate == null || !accountExpiredDate.isBefore(Instant.now());
    }

    @Override
    public boolean isAccountNonLocked() {
        return !accountLocked && (lockedUntil == null || !lockedUntil.isAfter(Instant.now()));
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return credentialsExpiredDate == null || !credentialsExpiredDate.isBefore(Instant.now());
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
