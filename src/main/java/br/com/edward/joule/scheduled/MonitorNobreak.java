// SPDX-License-Identifier: GPL-3.0-only
// SPDX-FileCopyrightText: 2026 Edward
package br.com.edward.joule.scheduled;

import br.com.edward.joule.enums.EnumFlagNobreak;
import br.com.edward.joule.enums.EnumStatusNobreak.Acao;
import br.com.edward.joule.model.NobreakModel;
import br.com.edward.joule.service.NobreakService;
import br.com.edward.joule.service.SshService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.TriggerContext;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

@Slf4j
@Component
@ConditionalOnExpression("!'${nobreak.serial-port:}'.isEmpty()")
@RequiredArgsConstructor(onConstructor = @__(@Lazy))
public class MonitorNobreak implements SchedulingConfigurer {

    static final int SEGUNDOS_EMERGENCIA = 30;

    private static final Set<EnumFlagNobreak> AVISOS_LOGADOS = EnumSet.of(EnumFlagNobreak.SEM_BATERIA, EnumFlagNobreak.BATERIA_VELHA, EnumFlagNobreak.CARGA_ALTA);

    private final NobreakService nobreakService;
    private final SshService sshService;

    @Value("${nobreak.shutdown-enabled}")
    private boolean shutdownEnabled;

    @Value("${nobreak.shutdown-after-seconds}")
    private int shutdownAfterSeconds;

    @Value("${nobreak.shutdown-delay-seconds}")
    private int shutdownDelaySeconds;

    @Value("${nobreak.monitor-interval-seconds}")
    private int intervaloSegundos;

    @Value("${nobreak.monitor-interval-battery-seconds}")
    private int intervaloBateriaSegundos;

    private Clock relogio = Clock.systemUTC();

    private volatile Instant emBateriaDesde;
    private NobreakModel ultimaLeituraEmFalta;
    private boolean inShutdown = false;
    private Set<EnumFlagNobreak> avisosAtivos = EnumSet.noneOf(EnumFlagNobreak.class);

    @PostConstruct
    void validar() {
        if (this.shutdownAfterSeconds < 1) {
            throw new IllegalStateException("SHUTDOWN_AFTER_SECONDS inválido (" + this.shutdownAfterSeconds + "). Use 1 ou mais.");
        }
        if (this.intervaloSegundos < 1 || this.intervaloBateriaSegundos < 1) {
            throw new IllegalStateException("MONITOR_INTERVAL_SECONDS e MONITOR_INTERVAL_BATTERY_SECONDS precisam ser 1 ou mais.");
        }
        if (!this.shutdownEnabled) {
            log.warn("| Desligamento automático DESATIVADO (SHUTDOWN_ENABLED=false). Nem nobreak nem servidores serão desligados.");
        }
    }

    @Override
    public void configureTasks(final ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::monitorar, this::proximaExecucao);
    }

    Instant proximaExecucao(final TriggerContext contexto) {
        final var base = Objects.requireNonNullElseGet(contexto.lastCompletion(), () -> Instant.now(this.relogio));
        return base.plusSeconds(Objects.isNull(this.emBateriaDesde) ? this.intervaloSegundos : this.intervaloBateriaSegundos);
    }

    public void monitorar() {

        final var status = this.nobreakService.status();
        if (Objects.isNull(status)) {
            if (Objects.nonNull(this.emBateriaDesde)) {
                log.warn("| Nobreak sem resposta durante a falta de energia; o prazo de desligamento continua contando.");
                this.tratarFalta(this.ultimaLeituraEmFalta);
            } else {
                log.warn("| Status null ignorado...");
            }
            return;
        }

        this.logarAvisosNovos(status);

        switch (status.getStatus().getAcao()) {
            case EMERGENCIA, CALMA -> this.tratarFalha(status);
            case CONTAR_FALTA -> this.tratarFalta(status);
            case NENHUMA -> {
                if (status.getInputVoltage() < 50) {
                    this.tratarFalta(status);
                } else {
                    this.normal();
                }
            }
        }
    }

    private void tratarFalha(final NobreakModel status) {
        if (this.inShutdown) {
            return;
        }

        final var confirmacao = this.nobreakService.status();
        if (Objects.isNull(confirmacao) || !ehFalha(confirmacao.getStatus().getAcao())) {
            log.warn("| Falha do nobreak não confirmada na releitura ({}). Ignorando.", status.getStatus().getDescricao());
            return;
        }

        final var emergencia = confirmacao.getStatus().getAcao() == Acao.EMERGENCIA;
        final var segundos = emergencia ? SEGUNDOS_EMERGENCIA : this.shutdownDelaySeconds;
        log.warn("| {}: {} (alertas: {}). Desligando em {}s, sem religamento automático.", emergencia ? "EMERGÊNCIA" : "FALHA", confirmacao.getStatus().getDescricao(), confirmacao.alertasTexto(), segundos);

        this.executarDesligamento(() -> this.nobreakService.desliga(segundos, false));
    }

    private void tratarFalta(final NobreakModel status) {
        final var agora = Instant.now(this.relogio);
        if (Objects.isNull(this.emBateriaDesde)) {
            this.emBateriaDesde = agora;
        }
        this.ultimaLeituraEmFalta = status;

        final var emBateria = Duration.between(this.emBateriaDesde, agora).toSeconds();
        log.warn("| Atenção: operando sem rede principal (Status: {} | Bateria: {}% | Entrada: {}V). Em bateria há {}s de {}s.", status.getStatus().getDescricao(), status.getBatteryPercentage().intValue(), status.getInputVoltage(), emBateria, this.shutdownAfterSeconds);

        if (!this.inShutdown && emBateria >= this.shutdownAfterSeconds) {
            log.info("| Tempo limite de segurança esgotado. Desligando.");
            this.executarDesligamento(this.nobreakService::desliga);
        }
    }

    private void normal() {
        this.inShutdown = false;
        if (Objects.nonNull(this.emBateriaDesde)) {
            log.info("| Energia estabilizada (rede OK) após {}s em bateria.", Duration.between(this.emBateriaDesde, Instant.now(this.relogio)).toSeconds());
            this.emBateriaDesde = null;
            this.ultimaLeituraEmFalta = null;
        }
    }

    private void logarAvisosNovos(final NobreakModel status) {
        final var atuais = status.getFlags().stream()
                .filter(AVISOS_LOGADOS::contains)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(EnumFlagNobreak.class)));
        final var novos = EnumSet.copyOf(atuais);
        novos.removeAll(this.avisosAtivos);
        this.avisosAtivos = atuais;

        novos.forEach(aviso -> log.warn("| Aviso do nobreak: {}.", aviso.getDescricao()));
    }

    private static boolean ehFalha(final Acao acao) {
        return acao == Acao.EMERGENCIA || acao == Acao.CALMA;
    }

    private void executarDesligamento(final BooleanSupplier comandoNobreak) {
        this.inShutdown = true;

        if (!this.shutdownEnabled) {
            log.warn("| Desligamento automático desativado (SHUTDOWN_ENABLED=false). Nenhum comando foi enviado.");
            return;
        }

        if (!this.armarNobreak(comandoNobreak)) {
            log.error("| O nobreak não confirmou o corte da saída: os servidores vão ficar desligados até alguém religar na mão.");
        }

        try {
            this.sshService.shutdownAllServers();
        } catch (final Exception e) {
            log.error("| Erro ao desligar os servidores: {}", e.getMessage(), e);
        }
    }

    private boolean armarNobreak(final BooleanSupplier comandoNobreak) {
        try {
            return comandoNobreak.getAsBoolean();
        } catch (final Exception e) {
            log.error("| Erro ao armar o desligamento do nobreak: {}", e.getMessage(), e);
            return false;
        }
    }
}
