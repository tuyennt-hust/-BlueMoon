package com.example.demo;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

@TestConfiguration(proxyBeanMethods = false)
class TestDataSourceConfiguration {

    private static final String TEST_JDBC_URL = "jdbc:mysql://127.0.0.1:3306/bluemoon_test";
    private static final String TEST_USERNAME = "bluemoon_tester";

    @Bean
    HikariDataSource dataSource(Environment environment) {
        String url = requireEnvironmentVariable("TEST_DB_URL");
        String username = requireEnvironmentVariable("TEST_DB_USERNAME");
        String password = requireEnvironmentVariable("TEST_DB_PASSWORD");

        if (!TEST_JDBC_URL.equals(url) || !TEST_USERNAME.equals(username)) {
            throw new IllegalStateException("Tests require local bluemoon_test with the bluemoon_tester account.");
        }

        Binder binder = Binder.get(environment);
        if (!url.equals(binder.bind("spring.datasource.url", String.class).orElse(null))
                || !username.equals(binder.bind("spring.datasource.username", String.class).orElse(null))
                || !url.equals(binder.bind("spring.datasource.hikari.jdbc-url", String.class).orElse(url))) {
            throw new IllegalStateException("Datasource overrides must keep the configured test URL and account.");
        }

        // Construct the pool directly so Spring datasource and Hikari overrides cannot change its connection.
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(url);
        dataSource.setUsername(username);
        dataSource.setPassword(password);
        dataSource.setDriverClassName("com.mysql.cj.jdbc.Driver");
        return dataSource;
    }

    @Bean
    HibernatePropertiesCustomizer rejectHibernateConnectionOverrides() {
        return properties -> {
            boolean hasConnectionOverride = properties.keySet().stream().anyMatch(key ->
                    key.startsWith("hibernate.connection.")
                            || key.startsWith("jakarta.persistence.jdbc.")
                            || key.equals("jakarta.persistence.jtaDataSource")
                            || key.equals("jakarta.persistence.nonJtaDataSource"));
            if (hasConnectionOverride) {
                throw new IllegalStateException("Hibernate tests must use the validated Spring test datasource.");
            }
        };
    }

    private static String requireEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required test environment variable: " + name);
        }
        return value;
    }
}
