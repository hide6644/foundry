package dev.foundry.support;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetupTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

@TestConfiguration(proxyBeanMethods = false)
public class GreenMailTestSupport {

    private static final GreenMail GREEN_MAIL = new GreenMail(ServerSetupTest.SMTP.dynamicPort())
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication());

    static {
        GREEN_MAIL.start();
        Runtime.getRuntime().addShutdownHook(new Thread(GREEN_MAIL::stop, "greenmail-shutdown"));
    }

    public static GreenMail greenMail() {
        return GREEN_MAIL;
    }

    @Bean
    DynamicPropertyRegistrar greenMailPropertiesRegistrar() {
        return registry -> {
            registry.add("spring.mail.host", () -> "127.0.0.1");
            registry.add("spring.mail.port", () -> GREEN_MAIL.getSmtp().getPort());
            registry.add("spring.mail.username", () -> "");
            registry.add("spring.mail.password", () -> "");
        };
    }
}
