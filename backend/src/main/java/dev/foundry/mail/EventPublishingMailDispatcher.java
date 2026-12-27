package dev.foundry.mail;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class EventPublishingMailDispatcher implements MailDispatcher {

    private final ApplicationEventPublisher eventPublisher;

    public EventPublishingMailDispatcher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Override
    public void dispatch(MailMessage message) {
        eventPublisher.publishEvent(new MailDeliveryEvent(message));
    }
}
