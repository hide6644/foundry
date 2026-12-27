package dev.foundry.io;

import dev.foundry.domain.User;
import java.util.Locale;

/**
 * Export projection intentionally excluding password hashes (MIG-08).
 */
public record ExportedUserRow(
        String username,
        String firstName,
        String lastName,
        String email
) {
    private static final String[] ENGLISH_HEADERS = {"Username", "First Name", "Last Name", "Email"};
    private static final String[] JAPANESE_HEADERS = {"ユーザ名", "名", "姓", "メールアドレス"};

    public static ExportedUserRow from(User user) {
        return new ExportedUserRow(
                user.getUsername(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail()
        );
    }

    /**
     * Localized headers strictly aligned with [username, firstName, lastName, email] (MIG-05).
     */
    public static String[] headersFor(Locale locale) {
        if (locale != null && Locale.JAPANESE.getLanguage().equals(locale.getLanguage())) {
            return JAPANESE_HEADERS.clone();
        }
        return ENGLISH_HEADERS.clone();
    }
}
