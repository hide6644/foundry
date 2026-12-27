package dev.foundry.mail;

public interface MailDispatcher {

    void dispatch(MailMessage message);
}
