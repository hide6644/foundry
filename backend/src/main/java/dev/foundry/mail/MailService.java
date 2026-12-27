package dev.foundry.mail;

import dev.foundry.config.AppProperties;
import dev.foundry.domain.User;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import java.io.IOException;
import java.io.StringWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Service;

@Service
public class MailService {

    private final MailDispatcher mailDispatcher;
    private final Configuration freemarkerConfig;
    private final MessageSource messageSource;
    private final AppProperties appProperties;

    public MailService(
            MailDispatcher mailDispatcher,
            Configuration freemarkerConfig,
            MessageSource messageSource,
            AppProperties appProperties
    ) {
        this.mailDispatcher = mailDispatcher;
        this.freemarkerConfig = freemarkerConfig;
        this.messageSource = messageSource;
        this.appProperties = appProperties;
    }

    public void sendSignupVerificationMail(User user, String rawToken, Locale locale) {
        String url = buildActionUrl("/signup/verify", user.getUsername(), rawToken);
        sendTemplatedMail(
                user,
                "mail/accountCreated.ftl",
                "signupForm.email.subject",
                "signupForm.email.message",
                url,
                locale
        );
    }

    public void sendAdminCreatedUserMail(User user, String rawToken, Locale locale) {
        String url = buildActionUrl("/password-reset", user.getUsername(), rawToken);
        sendTemplatedMail(
                user,
                "mail/accountCreated.ftl",
                "userSaveForm.email.subject",
                "userSaveForm.email.message",
                url,
                locale
        );
    }

    public void sendImportedUserInvitationMail(User user, String rawToken, Locale locale) {
        String url = buildActionUrl("/password-reset", user.getUsername(), rawToken);
        sendTemplatedMail(
                user,
                "mail/accountCreated.ftl",
                "userImport.invite.email.subject",
                "userImport.invite.email.message",
                url,
                locale
        );
    }

    public void sendPasswordRecoveryMail(User user, String rawToken, Locale locale) {
        String url = buildActionUrl("/password-reset", user.getUsername(), rawToken);
        sendTemplatedMail(
                user,
                "mail/passwordRecovery.ftl",
                "passwordForm.email.subject",
                "passwordForm.recovery.email.message",
                url,
                locale
        );
    }

    public void sendPasswordUpdatedMail(User user, Locale locale) {
        String url = stripTrailingSlash(appProperties.frontendBaseUrl()) + "/login";
        sendTemplatedMail(
                user,
                "mail/passwordUpdated.ftl",
                "passwordForm.email.subject",
                "passwordForm.email.message",
                url,
                locale
        );
    }

    private void sendTemplatedMail(
            User user,
            String templatePath,
            String subjectKey,
            String messageKey,
            String url,
            Locale locale
    ) {
        String localizedSubject = messageSource.getMessage(subjectKey, null, subjectKey, locale);
        String subject = "[" + appProperties.name() + "] " + localizedSubject;
        String messageBody = messageSource.getMessage(messageKey, null, messageKey, locale);

        Map<String, Object> model = new HashMap<>();
        model.put("user", user);
        model.put("message", messageBody);
        model.put("url", url);

        String body = renderTemplate(templatePath, model);
        mailDispatcher.dispatch(new MailMessage(user.getEmail(), subject, body));
    }

    private String renderTemplate(String templatePath, Map<String, Object> model) {
        try {
            Template template = freemarkerConfig.getTemplate(templatePath, StandardCharsets.UTF_8.name());
            StringWriter writer = new StringWriter();
            template.process(model, writer);
            return writer.toString();
        } catch (IOException | TemplateException ex) {
            throw new IllegalStateException("Failed to render email template: " + templatePath, ex);
        }
    }

    private String buildActionUrl(String path, String username, String rawToken) {
        String baseUrl = stripTrailingSlash(appProperties.frontendBaseUrl());
        String encodedUsername = URLEncoder.encode(username, StandardCharsets.UTF_8);
        String encodedToken = URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        return baseUrl + path + "?username=" + encodedUsername + "&token=" + encodedToken;
    }

    private String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
