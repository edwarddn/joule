// SPDX-License-Identifier: GPL-3.0-only
// SPDX-FileCopyrightText: 2026 Edward
package br.com.edward.joule.scheduled;

import br.com.edward.joule.enums.EnumFlagNobreak;
import br.com.edward.joule.enums.EnumStatusNobreak;
import br.com.edward.joule.model.NobreakModel;
import br.com.edward.joule.service.NobreakService;
import br.com.edward.joule.service.SshService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.TriggerContext;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

class MonitorNobreakTests {

    private static final Instant INICIO = Instant.parse("2026-12-11T21:49:24Z");

    private final NobreakService nobreakService = mock(NobreakService.class);
    private final SshService sshService = mock(SshService.class);

    private final MonitorNobreak monitor = monitor(true);

    private MonitorNobreak monitor(final boolean shutdownEnabled) {
        final var monitor = new MonitorNobreak(nobreakService, sshService);
        ReflectionTestUtils.setField(monitor, "shutdownEnabled", shutdownEnabled);
        ReflectionTestUtils.setField(monitor, "shutdownAfterSeconds", 60);
        ReflectionTestUtils.setField(monitor, "shutdownDelaySeconds", 60);
        ReflectionTestUtils.setField(monitor, "intervaloSegundos", 30);
        ReflectionTestUtils.setField(monitor, "intervaloBateriaSegundos", 10);
        ReflectionTestUtils.setField(monitor, "relogio", Clock.fixed(INICIO, ZoneOffset.UTC));
        return monitor;
    }

    @BeforeEach
    void setUp() {
        when(nobreakService.desliga()).thenReturn(true);
        when(nobreakService.desliga(anyInt(), anyBoolean())).thenReturn(true);
    }

    private void lerNoSegundo(final MonitorNobreak monitor, final long segundos) {
        ReflectionTestUtils.setField(monitor, "relogio", Clock.fixed(INICIO.plusSeconds(segundos), ZoneOffset.UTC));
        monitor.monitorar();
    }

    private void lerNoSegundo(final long segundos) {
        lerNoSegundo(monitor, segundos);
    }

    private NobreakModel.NobreakModelBuilder base() {
        return NobreakModel.builder()
                .inputVoltage(220.0)
                .batteryPercentage(80.0)
                .temperature(25)
                .status(EnumStatusNobreak.NORMAL);
    }

    private NobreakModel emBateria() {
        return base().inputVoltage(5.3).status(EnumStatusNobreak.EM_BATERIA).build();
    }

    @Test
    @DisplayName("Status null sem queda em andamento é ignorado sem desligar nada")
    void testStatusNuloNaoFazNada() {
        when(nobreakService.status()).thenReturn(null);

        monitor.monitorar();

        verify(nobreakService, never()).desliga();
        verifyNoInteractions(sshService);
    }

    @Test
    @DisplayName("Energia normal não dispara desligamento")
    void testEnergiaNormalNaoFazNada() {
        when(nobreakService.status()).thenReturn(base().build());

        monitor.monitorar();

        verify(nobreakService, never()).desliga();
        verifyNoInteractions(sshService);
    }

    @Test
    @DisplayName("Sobreaquecimento: relê, desliga em 30 s sem religar e desliga os servidores")
    void testSobreaquecimentoDesligaEm30s() {
        when(nobreakService.status()).thenReturn(base().temperature(95).status(EnumStatusNobreak.SOBREAQUECIMENTO).build());

        monitor.monitorar();

        verify(nobreakService, times(2)).status();
        verify(nobreakService).desliga(30, false);
        verify(sshService).shutdownAllServers();
    }

    @Test
    @DisplayName("Falha crítica e bateria crítica também desligam em 30 s sem religar")
    void testOutrasEmergencias() {
        when(nobreakService.status()).thenReturn(base().status(EnumStatusNobreak.FALHA_CRITICA).build());
        monitor(true).monitorar();
        verify(nobreakService).desliga(30, false);

        when(nobreakService.status()).thenReturn(base().status(EnumStatusNobreak.BATERIA_CRITICA).build());
        monitor(true).monitorar();
        verify(nobreakService, times(2)).desliga(30, false);
    }

    @Test
    @DisplayName("Falha do inversor: desliga no SHUTDOWN_DELAY, sem religar")
    void testFalhaCalma() {
        when(nobreakService.status()).thenReturn(base().flags(Set.of(EnumFlagNobreak.FALHA_INVERSOR)).status(EnumStatusNobreak.FALHA).build());

        monitor.monitorar();

        verify(nobreakService).desliga(60, false);
        verify(sshService).shutdownAllServers();
    }

    @Test
    @DisplayName("Falha que some na releitura não desliga nada")
    void testFalhaNaoConfirmada() {
        when(nobreakService.status()).thenReturn(base().status(EnumStatusNobreak.FALHA_CRITICA).build(), base().build());

        monitor.monitorar();

        verify(nobreakService, never()).desliga(anyInt(), anyBoolean());
        verifyNoInteractions(sshService);
    }

    @Test
    @DisplayName("Falha cuja releitura volta sem resposta não desliga nada")
    void testFalhaComReleituraNula() {
        when(nobreakService.status()).thenReturn(base().status(EnumStatusNobreak.FALHA_CRITICA).build(), (NobreakModel) null);

        monitor.monitorar();

        verify(nobreakService, never()).desliga(anyInt(), anyBoolean());
        verifyNoInteractions(sshService);
    }

    @Test
    @DisplayName("Emergência que continua nas leituras seguintes não rearma o nobreak")
    void testEmergenciaNaoRearma() {
        when(nobreakService.status()).thenReturn(base().status(EnumStatusNobreak.FALHA_CRITICA).build());

        monitor.monitorar();
        monitor.monitorar();

        verify(nobreakService, times(1)).desliga(30, false);
        verify(sshService, times(1)).shutdownAllServers();
    }

    @Test
    @DisplayName("Em bateria: desliga pelo relógio ao completar 60 s, não pelo número de leituras")
    void testEmBateriaDesligaPeloTempo() {
        when(nobreakService.status()).thenReturn(emBateria());

        lerNoSegundo(0);
        lerNoSegundo(10);
        lerNoSegundo(59);
        verify(nobreakService, never()).desliga();
        verifyNoInteractions(sshService);

        lerNoSegundo(60);
        verify(nobreakService).desliga();
        verify(nobreakService, never()).desliga(anyInt(), anyBoolean());
        verify(sshService).shutdownAllServers();
    }

    @Test
    @DisplayName("Entrada abaixo de 50 V conta como falta de energia mesmo sem a flag")
    void testEntradaZeradaSemFlag() {
        when(nobreakService.status()).thenReturn(base().inputVoltage(5.0).build());

        lerNoSegundo(0);
        lerNoSegundo(60);

        verify(nobreakService).desliga();
    }

    @Test
    @DisplayName("Rede que volta zera o relógio: a próxima queda conta do zero")
    void testRedeVoltandoZera() {
        when(nobreakService.status()).thenReturn(emBateria(), base().build(), emBateria(), emBateria());

        lerNoSegundo(0);
        lerNoSegundo(50);
        lerNoSegundo(60);
        lerNoSegundo(100);
        verify(nobreakService, never()).desliga();

        when(nobreakService.status()).thenReturn(emBateria());
        lerNoSegundo(120);
        verify(nobreakService).desliga();
    }

    @Test
    @DisplayName("Nobreak sem resposta no meio da queda não para o relógio")
    void testStatusNuloNaQuedaContinuaContando() {
        when(nobreakService.status()).thenReturn(emBateria(), (NobreakModel) null);

        lerNoSegundo(0);
        lerNoSegundo(60);

        verify(nobreakService).desliga();
        verify(sshService).shutdownAllServers();
    }

    @Test
    @DisplayName("Desliga uma vez só: leituras seguintes não rearmam o nobreak")
    void testNaoRearma() {
        when(nobreakService.status()).thenReturn(emBateria());

        lerNoSegundo(0);
        lerNoSegundo(60);
        lerNoSegundo(70);

        verify(nobreakService, times(1)).desliga();
        verify(sshService, times(1)).shutdownAllServers();
    }

    @Test
    @DisplayName("Arma o nobreak antes de desligar os servidores")
    void testArmaAntesDoSsh() {
        when(nobreakService.status()).thenReturn(emBateria());

        lerNoSegundo(0);
        lerNoSegundo(60);

        final var ordem = inOrder(nobreakService, sshService);
        ordem.verify(nobreakService).desliga();
        ordem.verify(sshService).shutdownAllServers();
    }

    @Test
    @DisplayName("Nobreak que não arma: desliga os servidores mesmo assim, uma vez só")
    void testNobreakNaoArmou() {
        when(nobreakService.desliga()).thenReturn(false);
        when(nobreakService.status()).thenReturn(emBateria());

        lerNoSegundo(0);
        lerNoSegundo(60);
        lerNoSegundo(70);

        verify(nobreakService, times(1)).desliga();
        verify(sshService, times(1)).shutdownAllServers();
    }

    @Test
    @DisplayName("Erro ao armar o nobreak não impede o desligamento dos servidores")
    void testErroAoArmar() {
        when(nobreakService.status()).thenReturn(base().status(EnumStatusNobreak.SOBREAQUECIMENTO).build());
        doThrow(new IllegalStateException("porta serial fora do ar")).when(nobreakService).desliga(30, false);

        monitor.monitorar();

        verify(sshService).shutdownAllServers();
    }

    @Test
    @DisplayName("Erro ao desligar os servidores não propaga nem rearma o nobreak")
    void testErroNoSsh() {
        when(nobreakService.status()).thenReturn(emBateria());
        doThrow(new IllegalStateException("rede fora do ar")).when(sshService).shutdownAllServers();

        lerNoSegundo(0);
        assertDoesNotThrow(() -> lerNoSegundo(60));
        lerNoSegundo(70);

        verify(nobreakService, times(1)).desliga();
    }

    @Test
    @DisplayName("Desligamento desativado: bateria esgotando o prazo não desliga nada")
    void testDesativadoEmBateriaNaoDesliga() {
        final var desativado = monitor(false);
        when(nobreakService.status()).thenReturn(emBateria());

        lerNoSegundo(desativado, 0);
        lerNoSegundo(desativado, 60);

        verify(nobreakService, never()).desliga();
        verifyNoInteractions(sshService);
    }

    @Test
    @DisplayName("Desligamento desativado: emergência não desliga nada")
    void testDesativadoEmergenciaNaoDesliga() {
        when(nobreakService.status()).thenReturn(base().status(EnumStatusNobreak.SOBREAQUECIMENTO).build());

        monitor(false).monitorar();

        verify(nobreakService, never()).desliga(anyInt(), anyBoolean());
        verifyNoInteractions(sshService);
    }

    @Test
    @DisplayName("SHUTDOWN_AFTER_SECONDS e intervalos menores que 1 são rejeitados na inicialização")
    void testValidacaoNaInicializacao() {
        final var prazo = monitor(true);
        ReflectionTestUtils.setField(prazo, "shutdownAfterSeconds", 0);
        assertThrows(IllegalStateException.class, prazo::validar);

        final var intervalo = monitor(true);
        ReflectionTestUtils.setField(intervalo, "intervaloSegundos", 0);
        assertThrows(IllegalStateException.class, intervalo::validar);

        final var intervaloBateria = monitor(true);
        ReflectionTestUtils.setField(intervaloBateria, "intervaloBateriaSegundos", 0);
        assertThrows(IllegalStateException.class, intervaloBateria::validar);

        assertDoesNotThrow(monitor(true)::validar);
        assertDoesNotThrow(monitor(false)::validar);
    }

    @Test
    @DisplayName("Primeira execução sem anterior: agenda a partir do relógio")
    void testPrimeiraExecucao() {
        assertThat(monitor.proximaExecucao(mock(TriggerContext.class))).isEqualTo(INICIO.plusSeconds(30));
    }

    @Test
    @DisplayName("Intervalo de leitura: 30 s com rede, 10 s em bateria")
    void testIntervaloDinamico() {
        final var contexto = mock(TriggerContext.class);
        when(contexto.lastCompletion()).thenReturn(INICIO);

        assertThat(monitor.proximaExecucao(contexto)).isEqualTo(INICIO.plusSeconds(30));

        when(nobreakService.status()).thenReturn(emBateria());
        lerNoSegundo(0);
        assertThat(monitor.proximaExecucao(contexto)).isEqualTo(INICIO.plusSeconds(10));

        when(nobreakService.status()).thenReturn(base().build());
        lerNoSegundo(10);
        assertThat(monitor.proximaExecucao(contexto)).isEqualTo(INICIO.plusSeconds(30));
    }
}
