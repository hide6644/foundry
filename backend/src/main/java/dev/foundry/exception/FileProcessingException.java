package dev.foundry.exception;

public class FileProcessingException extends RuntimeException {

    private final String messageKey;

    public FileProcessingException(String messageKey) {
        super(messageKey);
        this.messageKey = messageKey;
    }

    public FileProcessingException(String messageKey, Throwable cause) {
        super(messageKey, cause);
        this.messageKey = messageKey;
    }

    public String getMessageKey() {
        return messageKey;
    }
}
