// SPDX-License-Identifier: GPL-3.0-only
// SPDX-FileCopyrightText: 2026 Edward
package br.com.edward.joule.config;

import com.hivemq.client.mqtt.mqtt3.Mqtt3ClientConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MqttConfigTests {

    private static Mqtt3ClientConfig config(final String url, final String username, final String password) {
        return MqttConfig.clienteMqtt(url, "joule", username, password).build().getConfig();
    }

    @Test
    @DisplayName("ssl:// liga TLS, usa a porta da URL, autentica e reconecta sozinho")
    void testSslComAutenticacao() {
        final var config = config("ssl://mqtt.exemplo.com:8883", "edward", "segredo");

        assertThat(config.getServerHost()).isEqualTo("mqtt.exemplo.com");
        assertThat(config.getServerPort()).isEqualTo(8883);
        assertThat(config.getTransportConfig().getSslConfig()).isPresent();
        assertThat(config.getTransportConfig().getMqttConnectTimeoutMs()).isEqualTo(10_000);
        assertThat(config.getClientIdentifier()).hasValueSatisfying(id -> assertThat(id.toString()).isEqualTo("joule"));
        assertThat(config.getAutomaticReconnect()).isPresent();
        assertThat(config.getSimpleAuth()).hasValueSatisfying(auth -> {
            assertThat(auth.getUsername().toString()).isEqualTo("edward");
            assertThat(auth.getPassword()).hasValueSatisfying(senha -> assertThat(StandardCharsets.UTF_8.decode(senha).toString()).isEqualTo("segredo"));
        });
    }

    @Test
    @DisplayName("tcp:// sem porta e sem usuário: texto puro na 1883, sem autenticação")
    void testTcpSemAutenticacao() {
        final var config = config("tcp://mosquitto", "", "");

        assertThat(config.getServerHost()).isEqualTo("mosquitto");
        assertThat(config.getServerPort()).isEqualTo(1883);
        assertThat(config.getTransportConfig().getSslConfig()).isEmpty();
        assertThat(config.getSimpleAuth()).isEmpty();
    }

    @Test
    @DisplayName("Portas padrão: mqtts 8883, mqtt 1883, ws 80, wss 443")
    void testPortasPadrao() {
        assertThat(config("mqtts://broker", null, null).getServerPort()).isEqualTo(8883);
        assertThat(config("mqtt://broker", null, null).getServerPort()).isEqualTo(1883);
        assertThat(config("ws://broker", null, null).getServerPort()).isEqualTo(80);
        assertThat(config("wss://broker", null, null).getServerPort()).isEqualTo(443);
    }

    @Test
    @DisplayName("wss:// usa WebSocket com TLS e o caminho da URL")
    void testWebsocketSeguro() {
        final var config = config("wss://broker:9443/mqtt", null, null);

        assertThat(config.getServerPort()).isEqualTo(9443);
        assertThat(config.getTransportConfig().getSslConfig()).isPresent();
        assertThat(config.getTransportConfig().getWebSocketConfig()).hasValueSatisfying(ws -> assertThat(ws.getServerPath()).isEqualTo("mqtt"));
    }

    @Test
    @DisplayName("Esquema desconhecido ou ausente falha na inicialização")
    void testEsquemaInvalido() {
        assertThatThrownBy(() -> config("http://broker", null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> config("broker", null, null)).isInstanceOf(NullPointerException.class);
    }
}
