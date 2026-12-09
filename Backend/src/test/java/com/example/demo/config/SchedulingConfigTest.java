package com.example.demo.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SchedulingConfigTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(SchedulingConfig.class);

    @Test
    void schedulingIsDisabledWhenPropertyIsMissing() {
        contextRunner.run(context -> assertEquals(0,
                context.getBeanNamesForType(ScheduledAnnotationBeanPostProcessor.class).length));
    }

    @Test
    void schedulingCanBeEnabledByExplicitProperty() {
        contextRunner.withPropertyValues("bluemoon.scheduling.enabled=true")
                .run(context -> assertEquals(1,
                        context.getBeanNamesForType(ScheduledAnnotationBeanPostProcessor.class).length));
    }
}
