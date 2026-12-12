// SPDX-License-Identifier: GPL-3.0-only
// SPDX-FileCopyrightText: 2026 Edward
package br.com.edward.joule.config;

import com.hivemq.client.mqtt.mqtt3.Mqtt3ClientBuilder;
import com.hivemq.client.mqtt.mqtt3.Mqtt3ClientConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.integration.mqtt.client.core.Mqtt3ClientManager;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
class Mqtt3ClientManagerAssincrono extends Mqtt3ClientManager {

    private final AtomicBoolean encerrando;
    private volatile boolean rodando;

    private Mqtt3ClientManagerAssincrono(final Mqtt3ClientConfig config, final AtomicBoolean encerrando) {
        super(config);
        this.encerrando = encerrando;
    }

    static Mqtt3ClientManagerAssincrono criar(final Mqtt3ClientBuilder cliente) {
        final var encerrando = new AtomicBoolean();
        final var config = cliente.addDisconnectedListener(contexto -> {
            if (encerrando.get()) {
                contexto.getReconnector().reconnect(false);
            }
        }).build().getConfig();
        return new Mqtt3ClientManagerAssincrono(config, encerrando);
    }

    @Override
    public void start() {
        this.encerrando.set(false);
        this.rodando = true;
        this.getClient().toAsync().connect().whenComplete((ack, erro) -> {
            if (Objects.nonNull(erro)) {
                log.warn("| MQTT: falha ao conectar ({}); a reconexão automática segue tentando.", erro.getMessage());
            } else {
                log.info("| MQTT: conectado.");
            }
        });
    }

    @Override
    public void stop() {
        this.encerrando.set(true);
        this.rodando = false;
        this.getClient().toAsync().disconnect().whenComplete((nada, erro) -> {
            if (Objects.nonNull(erro)) {
                log.debug("| MQTT: desconexão sem conexão ativa ({}).", erro.getMessage());
            }
        });
    }

    @Override
    public boolean isRunning() {
        return this.rodando;
    }
}
