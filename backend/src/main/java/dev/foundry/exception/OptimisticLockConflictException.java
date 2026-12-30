package dev.foundry.exception;

public class OptimisticLockConflictException extends MessageKeyException {

    public OptimisticLockConflictException(String messageKey) {
        super(messageKey);
    }
}
