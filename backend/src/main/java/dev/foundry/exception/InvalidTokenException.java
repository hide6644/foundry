package dev.foundry.exception;

public class InvalidTokenException extends MessageKeyException {

    public InvalidTokenException(String messageKey) {
        super(messageKey);
    }
}
