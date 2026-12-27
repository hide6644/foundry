package dev.foundry;

import dev.foundry.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class FoundryApplication {

    public static void main(String[] args) {
        SpringApplication.run(FoundryApplication.class, args);
    }
}
