package dev.foundry.mail;

public interface MailTransport {

    void send(MailMessage message);
}
