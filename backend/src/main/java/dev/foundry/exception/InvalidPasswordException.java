package dev.foundry.exception;

public class InvalidPasswordException extends MessageKeyException {

    public InvalidPasswordException(String messageKey) {
        super(messageKey);
    }
}
