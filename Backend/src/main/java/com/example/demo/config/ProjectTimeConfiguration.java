package com.example.demo.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class ProjectTimeConfiguration {
    @Bean
    public Clock projectClock(
            @Value("${bluemoon.scheduling.time-zone:Asia/Ho_Chi_Minh}") String projectTimeZone) {
        return Clock.system(ZoneId.of(projectTimeZone));
    }
}
