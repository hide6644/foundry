package dev.foundry.exception;

public abstract class MessageKeyException extends RuntimeException {

    private final String messageKey;

    protected MessageKeyException(String messageKey) {
        super(messageKey);
        this.messageKey = messageKey;
    }

    protected MessageKeyException(String messageKey, Throwable cause) {
        super(messageKey, cause);
        this.messageKey = messageKey;
    }

    public String getMessageKey() {
        return messageKey;
    }
}
