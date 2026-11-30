package com.telecom.sim_order_platform.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/*
@TestConfiguration(proxyBeanMethods = false)
public class AppConfigTest {

    @Bean
    public Engine engine() {
        return new Engine();
    }

    @Bean
    public Car car() {
        return new Car(engine());
    }
    Car() and Engine() refers to two different Engine Beans:
    Engine() -> bean created by Spring.
    Car() -> New object created as usual Java.

    But if proxyBeanMethods = true (as by default) -
    Both functions will refer to same Engine bean created by Spring.
}
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainerConfiguration {
    /*
    @Bean //Used when we want to register a Bean where class belongs to an external library
    Means - not our code to add @Component.

    @ServiceConnection // Used when app depends on external infrastructure services.
    It provides Spring Boot with the connection details of the Testcontainers-managed PostgreSQL instance, taking precedence over our configured datasource properties.
    So DB user name password unset chytalum it will give automatically for this test
    */
    @Bean
    @ServiceConnection
    PostgreSQLContainer postgreSQLContainer() {
        return new PostgreSQLContainer("postgres:17");
    }
}
