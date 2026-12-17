// SPDX-License-Identifier: GPL-3.0-only
// SPDX-FileCopyrightText: 2026 Edward
package br.com.edward.joule.integration.impl;

import br.com.edward.joule.config.SshConfig;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import java.nio.file.Path;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.awaitility.Awaitility.await;

class SshIntegrationImplTests {

    private static final String USUARIO = "joule";
    private static final int PORTA_SSH = 2222;

    private static final GenericContainer<?> servidor = new GenericContainer<>("linuxserver/openssh-server:10.3_p1-r2-ls247")
            .withEnv("USER_NAME", USUARIO)
            .withEnv("PUID", "1000")
            .withEnv("PGID", "1000")
            .withExposedPorts(PORTA_SSH)
            .waitingFor(Wait.forListeningPort());

    @TempDir
    static Path chaves;

    private final SshIntegrationImpl ssh = new SshIntegrationImpl(configuracao());

    @BeforeAll
    static void subirServidor() throws Exception {
        servidor.start();
        for (final var tipo : new String[]{"ed25519", "rsa"}) {
            executar("ssh-keygen", "-q", "-t", tipo, "-N", "", "-f", "/tmp/id_" + tipo);
            executar("sh", "-c", "mkdir -p /config/.ssh && cat /tmp/id_" + tipo + ".pub >> /config/.ssh/authorized_keys"
                    + " && chown -R " + USUARIO + " /config/.ssh && chmod 700 /config/.ssh && chmod 600 /config/.ssh/authorized_keys");
            servidor.copyFileFromContainer("/tmp/id_" + tipo, chaves.resolve("id_" + tipo).toString());
        }
    }

    @AfterAll
    static void derrubarServidor() {
        servidor.stop();
    }

    private static String executar(final String... comando) throws Exception {
        final var resultado = servidor.execInContainer(comando);
        assertThat(resultado.getExitCode()).as("%s: %s", String.join(" ", comando), resultado.getStderr()).isZero();
        return resultado.getStdout();
    }

    private static SshConfig configuracao() {
        final var config = new SshConfig();
        config.setSshTimeout(5000);
        return config;
    }

    private static SshConfig.RemoteServer alvo(final String chave) {
        final var server = new SshConfig.RemoteServer();
        server.setName("container");
        server.setHost(servidor.getHost());
        server.setPort(servidor.getMappedPort(PORTA_SSH));
        server.setUser(USUARIO);
        server.setPrivateKeyPath(chaves.resolve(chave).toString());
        return server;
    }

    @ParameterizedTest(name = "chave {0}")
    @ValueSource(strings = {"id_ed25519", "id_rsa"})
    @DisplayName("Conecta com a chave e executa o comando no servidor")
    void executaComando(final String chave) {
        final var marcador = "/tmp/executado-" + chave;

        this.ssh.executarComando(alvo(chave), "touch " + marcador);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(servidor.execInContainer("test", "-f", marcador).getExitCode()).isZero());
    }

    @Test
    @DisplayName("Chave inexistente: não executa o comando e não lança")
    void chaveInexistente() throws Exception {
        this.ssh.executarComando(alvo("nao-existe"), "touch /tmp/nao-devia");

        assertThat(servidor.execInContainer("test", "-f", "/tmp/nao-devia").getExitCode()).isNotZero();
    }

    @Test
    @DisplayName("Servidor inacessível: registra a falha no log e não lança")
    void servidorInacessivel() {
        final var server = alvo("id_ed25519");
        server.setPort(1);

        assertThatNoException().isThrownBy(() -> this.ssh.executarComando(server, "true"));
    }
}
