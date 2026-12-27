package dev.foundry.exception;

public class InvalidTokenException extends RuntimeException {

    private final String messageKey;

    public InvalidTokenException(String messageKey) {
        super(messageKey);
        this.messageKey = messageKey;
    }

    public String getMessageKey() {
        return messageKey;
    }
}
