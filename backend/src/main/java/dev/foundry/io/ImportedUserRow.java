package dev.foundry.io;

public record ImportedUserRow(
        int rowNo,
        String username,
        String firstName,
        String lastName,
        String email
) {
}
