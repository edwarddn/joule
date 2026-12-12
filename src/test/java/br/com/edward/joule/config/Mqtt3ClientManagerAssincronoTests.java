// SPDX-License-Identifier: GPL-3.0-only
// SPDX-FileCopyrightText: 2026 Edward
package br.com.edward.joule.config;

import com.hivemq.client.mqtt.MqttClientState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class Mqtt3ClientManagerAssincronoTests {

    @Test
    @DisplayName("Broker fora do ar: start e stop voltam na hora e o stop encerra a reconexão")
    void testBrokerForaDoAr() {
        final var manager = Mqtt3ClientManagerAssincrono.criar(MqttConfig.clienteMqtt("tcp://localhost:1", "teste", null, null));
        manager.afterPropertiesSet();

        final var inicio = System.nanoTime();
        manager.start();
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(1));
        assertThat(manager.isRunning()).isTrue();
        assertThat(manager.isConnected()).isFalse();

        final var parada = System.nanoTime();
        manager.stop();
        assertThat(Duration.ofNanos(System.nanoTime() - parada)).isLessThan(Duration.ofSeconds(1));
        assertThat(manager.isRunning()).isFalse();

        await().atMost(Duration.ofSeconds(5)).until(() -> manager.getClient().getState() == MqttClientState.DISCONNECTED);
    }
}
