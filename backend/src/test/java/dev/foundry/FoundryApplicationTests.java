package dev.foundry;

import dev.foundry.support.PostgresTestContainerConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@Import(PostgresTestContainerConfig.class)
@ActiveProfiles("test")
class FoundryApplicationTests {

    @Test
    void contextLoads() {
    }
}
