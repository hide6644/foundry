package dev.foundry.mail;

import dev.foundry.config.AppProperties;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class MailEventListener {

    private static final Logger log = LoggerFactory.getLogger(MailEventListener.class);

    private final MailTransport mailTransport;
    private final AppProperties appProperties;

    public MailEventListener(MailTransport mailTransport, AppProperties appProperties) {
        this.mailTransport = mailTransport;
        this.appProperties = appProperties;
    }

    @Async("mailTaskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleMailDelivery(MailDeliveryEvent event) {
        sendWithRetry(event.message());
    }

    private void sendWithRetry(MailMessage message) {
        int maxAttempts = appProperties.mail().maxAttempts();
        Duration retryDelay = appProperties.mail().retryDelay();

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                mailTransport.send(message);
                return;
            } catch (RuntimeException ex) {
                if (attempt < maxAttempts) {
                    log.warn(
                            "Failed to deliver email (attempt {}/{}) to '{}' with subject '{}': {}",
                            attempt,
                            maxAttempts,
                            message.to(),
                            message.subject(),
                            ex.getMessage()
                    );
                    if (!sleepRetryDelay(retryDelay)) {
                        return;
                    }
                } else {
                    log.error(
                            "Giving up email delivery after {} attempts to '{}' with subject '{}'",
                            maxAttempts,
                            message.to(),
                            message.subject(),
                            ex
                    );
                }
            }
        }
    }

    private boolean sleepRetryDelay(Duration retryDelay) {
        if (retryDelay == null || retryDelay.isZero() || retryDelay.isNegative()) {
            return true;
        }
        try {
            Thread.sleep(retryDelay.toMillis());
            return true;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Email retry delay interrupted");
            return false;
        }
    }
}
