package com.lifeos.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-at-least-32-characters-long-for-hs256",
        "spring.cloud.gateway.routes[0].id=auth-service",
        "spring.cloud.gateway.routes[0].uri=http://localhost:9999",
        "spring.cloud.gateway.routes[0].predicates[0]=Path=/auth/**",
        "spring.cloud.gateway.routes[1].id=habit-service",
        "spring.cloud.gateway.routes[1].uri=http://localhost:9999",
        "spring.cloud.gateway.routes[1].predicates[0]=Path=/api/habits/**",
        "spring.cloud.gateway.routes[2].id=finance-service",
        "spring.cloud.gateway.routes[2].uri=http://localhost:9999",
        "spring.cloud.gateway.routes[2].predicates[0]=Path=/api/transactions/**"
})
class LifeosApiGatewayApplicationTests {

    @Test
    void contextLoads() {
        // Verifies that the Spring application context starts without errors.
    }
}
