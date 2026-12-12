// SPDX-License-Identifier: GPL-3.0-only
// SPDX-FileCopyrightText: 2026 Edward
package br.com.edward.joule.config;

import com.hivemq.client.mqtt.MqttClientTransportConfig;
import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt3.Mqtt3Client;
import com.hivemq.client.mqtt.mqtt3.Mqtt3ClientBuilder;
import com.hivemq.client.mqtt.mqtt3.message.auth.Mqtt3SimpleAuth;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.integration.channel.DirectChannel;
import org.springframework.integration.mqtt.client.core.Mqtt3ClientManager;
import org.springframework.integration.mqtt.client.outbound.Mqtt3MessageHandler;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageHandler;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

@Configuration
@ConditionalOnProperty(name = "mqtt.enabled", havingValue = "true", matchIfMissing = true)
public class MqttConfig {

    @Value("${mqtt.broker.url}")
    private String brokerUrl;

    @Value("${mqtt.broker.username}")
    private String username;

    @Value("${mqtt.broker.password}")
    private String password;

    @Value("${mqtt.client.id}")
    private String clientId;

    @Value("${mqtt.state-topic}")
    private String stateTopic;

    static Mqtt3ClientBuilder clienteMqtt(final String url, final String clientId, final String username, final String password) {
        final var uri = URI.create(url);
        final var esquema = Objects.requireNonNull(uri.getScheme(), "URL do broker MQTT sem esquema: " + url).toLowerCase(Locale.ROOT);
        final var seguro = switch (esquema) {
            case "tcp", "mqtt", "ws" -> false;
            case "ssl", "mqtts", "wss" -> true;
            default -> throw new IllegalArgumentException("Esquema de URL MQTT não suportado: " + esquema);
        };
        final var websocket = esquema.startsWith("ws");
        final var portaPadrao = websocket ? (seguro ? 443 : 80) : (seguro ? 8883 : 1883);

        var transporte = MqttClientTransportConfig.builder()
                .serverHost(uri.getHost())
                .serverPort(uri.getPort() > 0 ? uri.getPort() : portaPadrao)
                .mqttConnectTimeout(10, TimeUnit.SECONDS);
        if (seguro) {
            transporte = transporte.sslWithDefaultConfig();
        }
        if (websocket) {
            transporte = transporte.webSocketConfig().serverPath(Objects.requireNonNullElse(uri.getPath(), "").replaceFirst("^/", "")).applyWebSocketConfig();
        }

        var cliente = Mqtt3Client.builder()
                .identifier(clientId)
                .transportConfig(transporte.build())
                .automaticReconnectWithDefaultConfig();
        if (Objects.nonNull(username) && !username.isBlank()) {
            cliente = cliente.simpleAuth(Mqtt3SimpleAuth.builder().username(username).password(Objects.requireNonNullElse(password, "").getBytes(StandardCharsets.UTF_8)).build());
        }
        return cliente;
    }

    @Bean
    public Mqtt3ClientManager mqttClientManager() {
        return Mqtt3ClientManagerAssincrono.criar(clienteMqtt(this.brokerUrl, this.clientId, this.username, this.password));
    }

    @Bean
    public MessageChannel mqttOutboundChannel() {
        return new DirectChannel();
    }

    @Bean
    @ServiceActivator(inputChannel = "mqttOutboundChannel")
    public MessageHandler mqttOutbound(final Mqtt3ClientManager mqttClientManager) {
        final var messageHandler = new Mqtt3MessageHandler(mqttClientManager);
        messageHandler.setAsync(true);
        messageHandler.setDefaultTopic(this.stateTopic);
        messageHandler.setDefaultQos(MqttQos.AT_MOST_ONCE);
        return messageHandler;
    }
}
