package dev.foundry.mail;

public record MailDeliveryEvent(
        MailMessage message
) {
}
