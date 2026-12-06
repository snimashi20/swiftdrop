package com.swiftdrop.service;

import com.swiftdrop.CoreApiApplication;
import com.swiftdrop.controller.PasswordResetController;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = {CoreApiApplication.class, PasswordResetContextTest.Mocks.class})
@TestPropertySource(properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PasswordResetContextTest {

    @TestConfiguration
    static class Mocks {
        @Bean
        @Primary
        RabbitTemplate rabbitTemplate() {
            return Mockito.mock(RabbitTemplate.class);
        }
    }

    @Autowired
    private PasswordResetService passwordResetService;

    @Autowired
    private PasswordResetController passwordResetController;

    @Test
    void contextLoadsWithPasswordResetBeans() {
        assertThat(passwordResetService).isNotNull();
        assertThat(passwordResetController).isNotNull();
    }
}

