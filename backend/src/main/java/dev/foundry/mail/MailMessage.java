package dev.foundry.mail;

public record MailMessage(
        String to,
        String subject,
        String body
) {
}
