// SPDX-License-Identifier: GPL-3.0-only
// SPDX-FileCopyrightText: 2026 Edward
package br.com.edward.joule.config;

import br.com.edward.joule.integration.MqttIntegration;
import com.hivemq.client.mqtt.MqttGlobalPublishFilter;
import com.hivemq.client.mqtt.mqtt3.Mqtt3BlockingClient;
import com.hivemq.client.mqtt.mqtt3.Mqtt3Client;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.integration.mqtt.client.core.Mqtt3ClientManager;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest
class MqttBrokerTests implements MosquittoContainerConfig {

    @Autowired
    private MqttIntegration mqttIntegration;

    @Autowired
    private Mqtt3ClientManager mqttClientManager;

    private final List<Mqtt3BlockingClient> clientes = new ArrayList<>();

    private Mqtt3BlockingClient clienteDeTeste() {
        final var cliente = Mqtt3Client.builder()
                .identifier("teste-" + UUID.randomUUID())
                .serverHost(mosquitto.getHost())
                .serverPort(mosquitto.getMappedPort(PORTA_MQTT))
                .buildBlocking();
        cliente.connect();
        this.clientes.add(cliente);
        return cliente;
    }

    private static String texto(final byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8);
    }

    @AfterEach
    void desconectar() {
        this.clientes.forEach(Mqtt3BlockingClient::disconnect);
    }

    @Test
    @DisplayName("O Joule conecta no broker e publica pelo MqttIntegration ativo")
    void testConecta() {
        await().atMost(Duration.ofSeconds(10)).until(this.mqttClientManager::isConnected);
        assertThat(this.mqttIntegration.ativo()).isTrue();
    }

    @Test
    @DisplayName("Publish de objeto chega como JSON e fica retido para quem assina depois")
    void testPublishJsonRetido() throws InterruptedException {
        await().atMost(Duration.ofSeconds(10)).until(this.mqttClientManager::isConnected);
        final var ouvinte = this.clienteDeTeste();

        try (final var publicacoes = ouvinte.publishes(MqttGlobalPublishFilter.ALL)) {
            ouvinte.subscribeWith().topicFilter("joule/teste/retido").send();
            this.mqttIntegration.publish("joule/teste/retido", Map.of("battery_pct", 80), true);
            assertThat(texto(publicacoes.receive(10, TimeUnit.SECONDS).orElseThrow().getPayloadAsBytes())).isEqualTo("{\"battery_pct\":80}");
        }

        final var atrasado = this.clienteDeTeste();
        try (final var publicacoes = atrasado.publishes(MqttGlobalPublishFilter.ALL)) {
            atrasado.subscribeWith().topicFilter("joule/teste/retido").send();
            final var retido = publicacoes.receive(10, TimeUnit.SECONDS).orElseThrow();
            assertThat(retido.isRetain()).isTrue();
            assertThat(texto(retido.getPayloadAsBytes())).isEqualTo("{\"battery_pct\":80}");
        }
    }

    @Test
    @DisplayName("Publish de texto sem retained chega como está e não fica no broker")
    void testPublishTextoSemRetido() throws InterruptedException {
        await().atMost(Duration.ofSeconds(10)).until(this.mqttClientManager::isConnected);
        final var ouvinte = this.clienteDeTeste();

        try (final var publicacoes = ouvinte.publishes(MqttGlobalPublishFilter.ALL)) {
            ouvinte.subscribeWith().topicFilter("joule/teste/volatil").send();
            this.mqttIntegration.publish("joule/teste/volatil", "online");
            assertThat(texto(publicacoes.receive(10, TimeUnit.SECONDS).orElseThrow().getPayloadAsBytes())).isEqualTo("online");
        }

        final var atrasado = this.clienteDeTeste();
        try (final var publicacoes = atrasado.publishes(MqttGlobalPublishFilter.ALL)) {
            atrasado.subscribeWith().topicFilter("joule/teste/volatil").send();
            assertThat(publicacoes.receive(1, TimeUnit.SECONDS)).isEmpty();
        }
    }
}
