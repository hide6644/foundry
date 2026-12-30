package dev.foundry.io;

import dev.foundry.domain.User;

/**
 * Export projection intentionally excluding password hashes.
 */
public record ExportedUserRow(
        String username,
        String firstName,
        String lastName,
        String email
) {
    public static ExportedUserRow from(User user) {
        return new ExportedUserRow(
                user.getUsername(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail()
        );
    }
}
