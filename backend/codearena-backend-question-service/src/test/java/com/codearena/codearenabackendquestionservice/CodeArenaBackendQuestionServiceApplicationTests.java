package com.codearena.codearenabackendquestionservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.discovery.enabled=false",
        "spring.cloud.sentinel.enabled=false",
        "spring.session.store-type=none",
        "spring.datasource.url=jdbc:mysql://127.0.0.1:1/unused",
        "spring.datasource.hikari.initialization-fail-timeout=-1",
        "codearena.delivery-enabled=false",
        "CODEARENA_ADMIN_ACCOUNT="
})
class CodeArenaBackendQuestionServiceApplicationTests {

    @Test
    void contextLoads() {
    }

}
