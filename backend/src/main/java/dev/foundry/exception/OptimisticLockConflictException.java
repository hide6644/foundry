package dev.foundry.exception;

public class OptimisticLockConflictException extends RuntimeException {

    private final String messageKey;

    public OptimisticLockConflictException(String messageKey) {
        super(messageKey);
        this.messageKey = messageKey;
    }

    public String getMessageKey() {
        return messageKey;
    }
}
