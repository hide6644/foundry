package dev.foundry.exception;

public class ResourceNotFoundException extends MessageKeyException {

    public ResourceNotFoundException(String messageKey) {
        super(messageKey);
    }
}
