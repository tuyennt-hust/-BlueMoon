package com.example.demo.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.Clock;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProjectTimeConfigurationTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(ProjectTimeConfiguration.class);

    @Test
    void projectClockDefaultsToVietnamTimezone() {
        contextRunner.run(context -> assertEquals(ZoneId.of("Asia/Ho_Chi_Minh"),
                context.getBean(Clock.class).getZone()));
    }
}
