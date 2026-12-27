package dev.foundry.exception;

public class InvalidPasswordException extends RuntimeException {

    private final String messageKey;

    public InvalidPasswordException(String messageKey) {
        super(messageKey);
        this.messageKey = messageKey;
    }

    public String getMessageKey() {
        return messageKey;
    }
}
