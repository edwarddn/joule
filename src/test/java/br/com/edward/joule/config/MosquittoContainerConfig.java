// SPDX-License-Identifier: GPL-3.0-only
// SPDX-FileCopyrightText: 2026 Edward
package br.com.edward.joule.config;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

public interface MosquittoContainerConfig {

    int PORTA_MQTT = 1883;

    GenericContainer<?> mosquitto = new GenericContainer<>("eclipse-mosquitto:2.0.23")
            .withExposedPorts(PORTA_MQTT)
            .withCommand("mosquitto", "-c", "/mosquitto-no-auth.conf")
            .waitingFor(Wait.forListeningPort());

    static String urlDoBroker() {
        return "tcp://" + mosquitto.getHost() + ":" + mosquitto.getMappedPort(PORTA_MQTT);
    }

    @DynamicPropertySource
    static void configurarBrokerMqtt(final DynamicPropertyRegistry registry) {
        mosquitto.start();
        registry.add("mqtt.enabled", () -> "true");
        registry.add("mqtt.broker.url", MosquittoContainerConfig::urlDoBroker);
    }
}
