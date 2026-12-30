package dev.foundry.exception;

public class FileProcessingException extends MessageKeyException {

    public FileProcessingException(String messageKey) {
        super(messageKey);
    }

    public FileProcessingException(String messageKey, Throwable cause) {
        super(messageKey, cause);
    }
}
