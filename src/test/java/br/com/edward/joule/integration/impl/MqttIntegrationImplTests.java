// SPDX-License-Identifier: GPL-3.0-only
// SPDX-FileCopyrightText: 2026 Edward
package br.com.edward.joule.integration.impl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.integration.mqtt.client.support.MqttHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class MqttIntegrationImplTests {

    private final MessageChannel canal = mock(MessageChannel.class);
    private final MqttIntegrationImpl mqtt = new MqttIntegrationImpl(canal, JsonMapper.builder().build());

    private Message<?> enviada() {
        final var mensagem = ArgumentCaptor.forClass(Message.class);
        verify(canal).send(mensagem.capture());
        return mensagem.getValue();
    }

    @Test
    @DisplayName("Objeto vira JSON, com tópico e retained nos headers")
    void testObjetoViraJson() {
        mqtt.publish("joule/nobreak/status", Map.of("battery_pct", 80), true);

        final var mensagem = enviada();
        assertThat(mensagem.getPayload()).isEqualTo("{\"battery_pct\":80}");
        assertThat(mensagem.getHeaders()).containsEntry(MqttHeaders.TOPIC, "joule/nobreak/status").containsEntry(MqttHeaders.RETAINED, true);
    }

    @Test
    @DisplayName("String vai como está e sem retained por padrão")
    void testStringComoEsta() {
        mqtt.publish("joule/nobreak/online", "online");

        final var mensagem = enviada();
        assertThat(mensagem.getPayload()).isEqualTo("online");
        assertThat(mensagem.getHeaders()).containsEntry(MqttHeaders.RETAINED, false);
        assertThat(mqtt.ativo()).isTrue();
    }

    @Test
    @DisplayName("byte[] vai como está")
    void testBytesComoEstao() {
        final var bytes = new byte[]{1, 2, 3};
        mqtt.publish("joule/x", bytes);

        assertThat(enviada().getPayload()).isSameAs(bytes);
    }
}
