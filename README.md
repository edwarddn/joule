# Joule: monitor de nobreak Ragtech para Home Assistant

Monitor de nobreak Ragtech (linha Easy Pro / New Easy Pro NEP) via USB que publica a telemetria no
Home Assistant por MQTT e, quando a energia não volta, desliga os servidores com segurança antes
que a bateria acabe. Quando a energia volta, o nobreak religa a saída e os servidores sobem
sozinhos.

Foi escrito para uso doméstico, roda em container e não depende de nuvem nem de serviço externo.

> **In English:** Joule is a USB monitor for Ragtech UPS units (Easy Pro / New Easy Pro NEP line).
> It publishes telemetry and alarms to Home Assistant via MQTT Discovery and, when the power does not
> come back, safely shuts down your servers over SSH before the battery runs out. When the power
> returns, the UPS turns its output back on and the servers boot by themselves. Runs in Docker on
> `linux/amd64` and `linux/arm64` (Raspberry Pi). Tested only on the Ragtech 4162 (NEP 1200). The
> rest of the documentation is in Brazilian Portuguese; issues in English are welcome.

## Aviso importante, leia antes de usar

Este projeto foi feito por **engenharia reversa**, sem nenhuma documentação oficial do protocolo.

* Eu **nunca tive acesso** a documentação técnica, especificação, SDK ou firmware fornecidos pela
  Ragtech.
* O mapa do protocolo (endereços, fórmulas de conversão, bits de status e comandos) foi montado a
  partir de informações de origem não oficial, que podem estar incompletas ou erradas, e **só foi
  validado no meu equipamento**, o 4162. Nos outros modelos da linha, os valores lidos e os comandos
  enviados podem estar errados, mesmo que o modelo pareça igual.
* Este projeto **não tem nenhum vínculo** com a Ragtech Eletrônica Industrial Ltda. Não é
  autorizado, homologado, patrocinado nem revisado por ela. "Ragtech", "Easy Pro" e "Supervise" são
  marcas de seus titulares e aparecem aqui apenas para indicar com qual equipamento o software foi
  testado e qual software ele substitui.

**Use por sua conta e risco.** Este software envia comandos que cortam a saída do nobreak e
desligam máquinas. Um comando interpretado de forma diferente pelo seu equipamento pode causar
desligamento inesperado, perda de dados, corrupção de sistemas de arquivos ou dano a hardware. O
autor não se responsabiliza por nada disso. O software é fornecido **sem qualquer garantia**, nos
termos da GPL-3.0 (veja a seção [Licença](#licença)).

Antes de confiar nele, teste com carga sem importância, acompanhe os logs e confirme que os
valores lidos batem com o que o painel do seu nobreak mostra.

## Uma alternativa ao Supervise 8

O software oficial da Ragtech para esta linha de nobreaks é o **Supervise 8**, distribuído só para
Windows e para Linux em pacote `.deb`. Não existe versão para **ARM** (Raspberry Pi e similares) nem
para **macOS**.

O Joule nasceu para cobrir essa lacuna. A imagem é publicada para `linux/amd64` e `linux/arm64`,
então roda tanto num servidor ou mini PC x86 quanto num Raspberry Pi. Além do desligamento
automático, ele entrega monitoramento contínuo e integração com o Home Assistant por MQTT, com os
sensores criados automaticamente.

Até agora ele **só foi testado em Linux, rodando em Docker**. Se você usar no macOS ou no Windows,
funcionando ou não, deixe seu feedback numa [issue](https://github.com/edwarddn/joule/issues). É
assim que a lista de plataformas suportadas cresce.

## Joule ou NUT?

O [Network UPS Tools](https://networkupstools.org/) (NUT) tem um driver
[`ragtech`](https://networkupstools.org/docs/man/ragtech.html) para a mesma linha Easy Pro, também
feito por engenharia reversa e marcado como experimental. Se você já usa NUT na sua rede, vale
olhar.

O Joule é uma alternativa independente, para quem quer algo pronto sem montar a pilha do NUT:

* um container só, para `amd64` e `arm64`, configurado por variáveis de ambiente;
* entidades criadas sozinhas no Home Assistant por MQTT Discovery, incluindo avisos e falhas do
  nobreak;
* desligamento dos servidores por SSH, na ordem que você definir, sem instalar cliente nenhum
  neles;
* religamento automático: na falta de energia, o nobreak é armado para cortar a saída e religá-la
  quando a rede voltar.

## Equipamento testado

| Fabricante | Modelo                                     | Conexão   | Situação              |
| ---------- | ------------------------------------------ | --------- | --------------------- |
| Ragtech    | 4162 New Easy Pro NEP 1200 (`EASY 1200 TI`) | USB (CDC) | Testado em uso diário |

### Em teoria compatíveis

O nobreak informa o próprio modelo, e o Joule ajusta as fórmulas sozinho para estes, que **talvez** funcionem, porque provavelmente compartilham o mesmo mapa de memória do 4162 e mudam só a potência, a tensão de saída, a bateria e a calibração da
corrente. **Nenhum deles foi testado.** Ao subir com um deles, o Joule avisa no log.

| Modelo         | Potência | Saída | Bateria |
| -------------- | -------- | ----- | ------- |
| `EASY 600 TI`  | 600 VA   | 115 V | 12 V    |
| `EASY 600 M2`  | 600 VA   | 220 V | 12 V    |
| `EASY 700 TI`  | 700 VA   | 115 V | 12 V    |
| `EASY 700 M2`  | 700 VA   | 220 V | 12 V    |
| `EASY 900 TI`  | 900 VA   | 115 V | 12 V    |
| `EASY 900 M2`  | 900 VA   | 220 V | 12 V    |
| `EASY 1200 M2` | 1200 VA  | 220 V | 12 V    |
| `EASY 1300 TI` | 1300 VA  | 115 V | 24 V    |
| `EASY 1300 M2` | 1300 VA  | 220 V | 24 V    |
| `EASY 1400 TI` | 1400 VA  | 115 V | 24 V    |
| `EASY 1400 M2` | 1400 VA  | 220 V | 24 V    |
| `EASY 1600 TI` | 1600 VA  | 115 V | 24 V    |
| `EASY 1600 M2` | 1600 VA  | 220 V | 24 V    |
| `EASY 1800 TI` | 1800 VA  | 115 V | 24 V    |
| `EASY 1800 M2` | 1800 VA  | 220 V | 24 V    |
| `EASY 2000 TI` | 2000 VA  | 115 V | 24 V    |
| `EASY 2000 M2` | 2000 VA  | 220 V | 24 V    |
| `EASY 2200 TI` | 2200 VA  | 115 V | 24 V    |
| `EASY 2200 M2` | 2200 VA  | 220 V | 24 V    |

Se o seu é um deles, conte numa issue se funcionou, com ou sem sucesso. É assim que ele entra na
tabela de testados.

### Tem outro modelo?

Outras linhas da Ragtech (Senium, Infinium, Save, Precision...) provavelmente usam mapas diferentes e **não são
suportadas**. Dá para tentar adicionar o suporte a partir dos logs do seu equipamento. Suba com log
em debug:

```yaml
    environment:
      LOGGING_LEVEL_BR_COM_EDWARD_JOULE: DEBUG
```

Cada troca com o nobreak passa a sair assim, comando e resposta:

```
| [serial] AA 04 00 80 1E 9E -> AA 09 00 0C 59 09 A7 D1 FF ...
```

Abra uma issue com o modelo exato (o da etiqueta) e os logs completos, incluindo o handshake do
início, alguns minutos com a rede normal e, se puder, uma falta de energia forçada (tirar o nobreak
da tomada por um minuto, com uma carga sem importância ligada).

## O que ele faz

1. Abre a porta USB do nobreak, faz o handshake e passa a consultar o status em intervalo
   configurável.
2. Lê a memória do nobreak e extrai tensão de entrada e saída, corrente, potência estimada,
   frequência, tensão e carga da bateria, temperatura interna, modelo, firmware e as 20 flags de
   estado, aviso e falha.
3. Publica o estado em um tópico MQTT retido e registra os sensores no Home Assistant por MQTT
   Discovery, sem precisar editar nenhum YAML do HA.
4. Se a rede elétrica cai e não volta dentro do limite configurado, arma o desligamento do nobreak
   **com religamento automático** e manda `poweroff` nos servidores cadastrados, via SSH. Quando a
   energia volta, o nobreak religa a saída sozinho.
5. Se o nobreak acusa uma falha grave (sobretemperatura, curto-circuito, sobrecarga, tensão de
   saída anormal, fim de bateria), a bateria fica crítica fora da rede ou a temperatura passa de
   `CRITICAL_TEMPERATURE`, arma o desligamento em 30 segundos, tempo para o `poweroff` dos
   servidores terminar, e **sem** religamento automático.
6. Se a falha é do inversor ou de tensão da bateria, que não derrubam a energia enquanto houver
   rede, desliga com o tempo normal de `SHUTDOWN_DELAY`, também **sem** religamento automático.
   Com o nobreak em falha, é melhor alguém olhar antes de religar.

Antes de desligar por falha, o Joule relê o nobreak para confirmar, e não age sobre um pacote
corrompido.

Cada etapa é opcional. Dá para usar só a telemetria, só o desligamento, ou os dois.

## Entidades criadas no Home Assistant

Com o discovery ligado, aparece um dispositivo chamado "Nobreak" com estas entidades:

![Dispositivo Nobreak no Home Assistant](docs/home-assistant.png)

| Entidade                                    | Descrição                                           | Unidade |
| ------------------------------------------- | --------------------------------------------------- | ------- |
| `sensor.nobreak_in_volt`                    | Tensão de entrada                                   | V       |
| `sensor.nobreak_out_volt`                   | Tensão de saída                                     | V       |
| `sensor.nobreak_out_amp`                    | Corrente de saída                                   | A       |
| `sensor.nobreak_power`                      | Potência estimada (carga × potência nominal × 0,7)  | W       |
| `sensor.nobreak_freq`                       | Frequência                                          | Hz      |
| `sensor.nobreak_bat_volt`                   | Tensão da bateria                                   | V       |
| `sensor.nobreak_bat_level`                  | Nível da bateria                                    | %       |
| `sensor.nobreak_temp`                       | Temperatura interna                                 | °C      |
| `sensor.nobreak_load`                       | Carga de saída                                      | %       |
| `sensor.nobreak_status`                     | Status operacional                                  | texto   |
| `sensor.nobreak_alertas`                    | Avisos e falhas ativos, ou "nenhum"                 | texto   |
| `sensor.nobreak_desligamento`               | Desligamento armado ("em 45 s") ou "nenhum"         | texto   |
| `binary_sensor.nobreak_em_bateria`          | Operando em bateria                                 |         |
| `binary_sensor.nobreak_bateria_baixa`       | Bateria baixa                                       |         |
| `binary_sensor.nobreak_sobrecarga`          | Carga alta ou falha de sobrecarga                   |         |
| `binary_sensor.nobreak_falha`               | Qualquer falha ativa                                |         |
| `binary_sensor.nobreak_rede_sincronizada`   | Sincronizado com a rede elétrica                    |         |

Na seção de diagnóstico ficam modelo, firmware do nobreak, sensibilidade de rede, tensão nominal
de entrada e potência nominal.

A corrente e a frequência dependem de valores de calibração gravados no nobreak. Se ele não os
informar, as duas ficam como desconhecidas em vez de mostrar um número errado.

O prefixo `nobreak` vem de `HA_DEVICE_ID` e pode ser trocado, útil se você tiver mais de um
equipamento.

## Pré-requisitos

* Um nobreak compatível ligado por USB na máquina que vai rodar o Joule.
* Docker e Docker Compose, em máquina `amd64` ou `arm64`. Para build local, Java 25 e Maven 4 (o
  wrapper `./mvnw` já resolve o Maven).
* Um broker MQTT, por exemplo Mosquitto, **somente se** você quiser a telemetria. Sem broker,
  basta desligar o MQTT.
* Servidores configurados para ligar sozinhos quando a energia volta, **somente se** você quiser
  o religamento automático. Veja [Religamento automático](#religamento-automático-quando-a-energia-volta).

A porta costuma aparecer como `/dev/ttyACM0`. Confirme com:

```bash
ls -l /dev/ttyACM* /dev/ttyUSB*
dmesg | grep -i tty
```

## Como rodar

### Docker Compose

A imagem publicada é `edwarddn/joule`. Este exemplo monitora o nobreak, publica no Home Assistant e
desliga dois servidores por SSH, o servidor de DNS com AdGuard Home
e o homelab onde o próprio Joule roda:

```yaml
services:
  joule:
    image: edwarddn/joule:latest
    container_name: joule
    restart: unless-stopped
    environment:
      TZ: America/Sao_Paulo
      JAVA_TOOL_OPTIONS: >-
        -Duser.language=pt -Duser.country=BR
        -Duser.timezone=America/Sao_Paulo -Dfile.encoding=UTF-8
        --enable-native-access=ALL-UNNAMED

      # MQTT
      MQTT_URL: ${MQTT_URL}
      MQTT_USER: ${MQTT_USER}
      MQTT_PASS: ${MQTT_PASS}

      # Configuração do nobreak
      NOBREAK_PORT: /dev/ttyACM0

      # Servidor 1: AdGuard, DNS da rede (índice 0)
      SSH_SERVERS_0_NAME: AdGuard
      SSH_SERVERS_0_HOST: 192.168.1.20
      SSH_SERVERS_0_PORT: 22
      SSH_SERVERS_0_USER: usuario
      SSH_SERVERS_0_PRIVATE_KEY_PATH: /keys/id_ed25519

      # Servidor 2: Homelab (índice 1), a máquina que hospeda o Joule, por isso vai por último
      SSH_SERVERS_1_NAME: Homelab
      SSH_SERVERS_1_HOST: 192.168.1.30
      SSH_SERVERS_1_PORT: 22
      SSH_SERVERS_1_USER: usuario
      SSH_SERVERS_1_PRIVATE_KEY_PATH: /keys/id_ed25519
    devices:
      - /dev/ttyACM0:/dev/ttyACM0
    volumes:
      - ./logs:/workspace/logs
      - /home/usuario/.ssh/id_ed25519:/keys/id_ed25519:ro
```

As credenciais do MQTT ficam num `.env` ao lado do `docker-compose.yml`, fora do versionamento:

```bash
MQTT_URL=tcp://192.168.1.10:1883
MQTT_USER=usuario_mqtt
MQTT_PASS=senha_mqtt
```

O MQTT funciona com ou sem criptografia, e quem decide é o esquema da URL:

```bash
# Sem criptografia, em texto puro (porta padrão 1883)
MQTT_URL=tcp://192.168.1.10:1883

# Com TLS (porta padrão 8883)
MQTT_URL=ssl://mqtt.minhacasa.com.br:8883
```

Com `ssl://`, o certificado do broker é validado pela cadeia de confiança padrão do Java, então um
certificado de autoridade pública, como o do Let's Encrypt, funciona sem configuração extra. Sem
TLS, usuário e senha trafegam em texto puro, então prefira `ssl://` se o broker estiver fora da sua
rede local.

Com os padrões, o desligamento começa cerca de 1 minuto depois de o Joule perceber a queda.

Suba com `docker compose up -d` e acompanhe com `docker compose logs -f joule`.

O arquivo [`docker-compose.yml`](docker-compose.yml) deste repositório traz outro exemplo, com
Mosquitto junto, e o [`.env.example`](.env.example) lista todas as variáveis com comentários.

### Sem Home Assistant e sem broker MQTT

Se você quer apenas o desligamento automático dos servidores e não usa Home Assistant, desligue o
MQTT. A aplicação não tenta se conectar a broker nenhum e a telemetria vai para o log da aplicação.

```yaml
    environment:
      MQTT_ENABLED: "false"
```

Se você usa MQTT com outro consumidor, mas não usa Home Assistant, mantenha o MQTT ligado e desligue
só o discovery. O estado continua sendo publicado em `joule/nobreak/status`.

```yaml
    environment:
      HA_DISCOVERY_ENABLED: "false"
```

### Sem desligar servidor nenhum

É o comportamento padrão. Enquanto você não cadastrar nenhum servidor em `SSH_SERVERS_*`, o Joule
só monitora, publica a telemetria e, na falta de energia prolongada, arma o desligamento do próprio
nobreak. Nenhuma máquina recebe comando.

Para não desligar nem o nobreak, desative o desligamento automático:

```yaml
    environment:
      SHUTDOWN_ENABLED: "false"
```

Isso vale para todos os gatilhos, inclusive a temperatura crítica e as falhas do nobreak. O Joule continua
monitorando e publicando a telemetria, e registra no log quando teria desligado.

### Desligando servidores por SSH

Cada servidor é um bloco numerado a partir de zero, como no exemplo acima. A ordem importa: os
servidores são desligados na ordem em que aparecem, então **deixe por último a máquina que hospeda
o Joule**, senão ela cai antes de mandar o comando nas outras.

A chave privada entra no container como volume somente leitura, e o caminho em
`SSH_SERVERS_<n>_PRIVATE_KEY_PATH` é o de **dentro** do container (`/keys/id_ed25519` no exemplo).

Em cada servidor de destino, o usuário precisa poder desligar sem senha. Crie o arquivo
`/etc/sudoers.d/joule` com:

```
usuario ALL=(ALL) NOPASSWD: /sbin/poweroff
```

Valide com `sudo visudo -c` e teste manualmente antes de contar com isso:

```bash
ssh -i ~/.ssh/id_ed25519 usuario@192.168.1.20 'sudo -n poweroff --help'
```

Se um servidor falhar, o erro é registrado no log e os demais continuam sendo desligados.

A verificação de host key está desativada, porque em um desligamento de emergência não há como
tratar chave desconhecida. Use isso apenas em rede que você controla.

## Religamento automático quando a energia volta

No desligamento por falta de energia prolongada, o Joule arma o nobreak no modo **desliga e
religa**:

1. Manda `poweroff` nos servidores.
2. Depois de `SHUTDOWN_DELAY` segundos, o nobreak corta a saída.
3. Quando a rede elétrica volta, o nobreak religa a saída sozinho.

O nobreak só devolve a energia. Quem decide se o servidor liga é o próprio servidor, e a maioria
dos PCs, por padrão, fica desligada quando a energia volta. Por isso é preciso configurar cada
máquina para ligar ao receber energia.

### Configurando a BIOS/UEFI

Entre na BIOS (em geral `Del`, `F2` ou `F7` na inicialização) e procure a opção de comportamento
após queda de energia. O nome muda conforme o fabricante:

| Nome da opção                       | Valor que liga a máquina |
| ----------------------------------- | ------------------------ |
| Restore on AC Power Loss            | Power On                 |
| AC Power Recovery / AC Back         | Power On / Always On     |
| After Power Failure                 | Power On                 |
| Power On After Power Fail           | On                       |
| State After G3                      | S0 State                 |

Costuma ficar em menus como Advanced, Power, Power Management, APM ou Chipset. Em mini PCs com
BIOS AMI Aptio é comum aparecer como **State After G3**, dentro de Chipset.

**Armadilha:** não use **Last State** (ou "Memória", "Previous State"). O servidor foi desligado
por `poweroff` antes do corte, então o último estado dele é desligado e ele não vai ligar.

### Raspberry Pi

Não precisa configurar nada. O Raspberry Pi não tem BIOS e liga sozinho sempre que recebe
energia.

### Testando

Com a máquina desligada por `sudo poweroff`, tire da tomada, espere alguns segundos e ligue de
novo. Ela deve ligar sozinha. Dá para testar direto na tomada, sem envolver o nobreak.

### Quando o religamento não acontece

Nos desligamentos por falha (falha acusada pelo nobreak, bateria crítica fora da rede ou
temperatura acima de `CRITICAL_TEMPERATURE`), o Joule desliga **sem** religamento automático,
porque não é seguro voltar a ligar com o nobreak nesse estado. Depois de resolver o problema, ligue o nobreak manualmente pelo botão.

## Variáveis de ambiente

### Nobreak

| Variável                   | Padrão         | Descrição                                                                       |
| ------------------------------------------- | --------------------------------------------------- | ------- |
| `NOBREAK_PORT`             | `/dev/ttyACM0` | Porta serial do nobreak dentro do container. Vazio desliga o monitoramento.     |
| `MONITOR_INTERVAL_SECONDS` | `30`           | Intervalo entre leituras de status com a rede normal.                           |
| `MONITOR_INTERVAL_BATTERY_SECONDS` | `10`   | Intervalo entre leituras enquanto o nobreak está em bateria.                    |
| `SHUTDOWN_ENABLED`         | `true`         | `false` desativa todo desligamento automático, inclusive os de emergência.      |
| `SHUTDOWN_AFTER_SECONDS`   | `60`           | Segundos seguidos em bateria, contados pelo relógio, antes de iniciar o desligamento. Mínimo 1. |
| `SHUTDOWN_DELAY`           | `60`           | Segundos entre o comando e o corte da saída do nobreak. Faixa aceita: 1 a 90.   |
| `CRITICAL_TEMPERATURE`     | `90`           | Acima disso desliga em 30 segundos, sem religamento automático, mesmo que o nobreak não acuse sobretemperatura. |

Com os padrões, o Joule percebe a queda em até 30 segundos, passa a ler a cada 10 e começa o
desligamento quando completa 60 segundos em bateria; as máquinas ainda têm 60 segundos antes de o
nobreak cortar a saída. Se a rede voltar antes, a contagem zera. Se o nobreak parar de responder no
meio da queda, a contagem continua. Antes de mandar o `poweroff`, o Joule relê o nobreak para
confirmar que o corte foi armado e tenta até 3 vezes. Nos desligamentos por falha o tempo não depende
de `SHUTDOWN_AFTER_SECONDS`: são 30 segundos nas falhas graves e `SHUTDOWN_DELAY` nas do inversor e
da bateria.

### MQTT

| Variável           | Padrão                 | Descrição                                                       |
| ------------------------------------------- | --------------------------------------------------- | ------- |
| `MQTT_ENABLED`     | `true`                 | `false` desliga o MQTT por completo e joga a telemetria no log. |
| `MQTT_URL`         | `tcp://localhost:1883` | `tcp://` sem criptografia ou `ssl://` com TLS.                  |
| `MQTT_USER`        | vazio                  | Usuário do broker. Vazio conecta sem autenticação.              |
| `MQTT_PASS`        | vazio                  | Senha do broker.                                                |
| `MQTT_STATE_TOPIC` | `joule/nobreak/status` | Tópico onde o estado é publicado, com retained ligado.          |

### Home Assistant

| Variável               | Padrão          | Descrição                                                         |
| ------------------------------------------- | --------------------------------------------------- | ------- |
| `HA_DISCOVERY_ENABLED` | `true`          | `false` não registra as entidades, mas segue publicando o estado. |
| `HA_DISCOVERY_PREFIX`  | `homeassistant` | Prefixo de discovery, o mesmo configurado no HA.                  |
| `HA_DEVICE_ID`         | `nobreak`       | Identificador do dispositivo e prefixo das entidades.             |

### SSH

| Variável                           | Padrão             | Descrição                                       |
| ------------------------------------------- | --------------------------------------------------- | ------- |
| `SSH_TIMEOUT`                      | `5000`             | Timeout de conexão e leitura, em milissegundos. |
| `SSH_SHUTDOWN_COMMAND`             | `sudo -n poweroff` | Comando enviado a cada servidor.                |
| `SSH_SERVERS_<n>_NAME`             |                    | Nome do servidor, só para aparecer no log.      |
| `SSH_SERVERS_<n>_HOST`             |                    | IP ou hostname.                                 |
| `SSH_SERVERS_<n>_PORT`             | `22`               | Porta SSH.                                      |
| `SSH_SERVERS_<n>_USER`             |                    | Usuário que executa o comando.                  |
| `SSH_SERVERS_<n>_PRIVATE_KEY_PATH` |                    | Caminho da chave privada dentro do container.   |

## Formato da telemetria

Payload publicado em `MQTT_STATE_TOPIC`:

```json
{
  "input_volt": 212.0,
  "output_volt": 111.6,
  "battery_volt": 13.3,
  "battery_pct": 100,
  "output_amp": 0.46,
  "real_power": 25.2,
  "frequency": 60.0,
  "temperature": 47,
  "load_pct": 3,
  "desligamento": "nenhum",
  "modelo": 6,
  "modelo_nome": "EASY 1200 TI",
  "modelo_testado": true,
  "firmware": 1.4,
  "nominal_input_volt": 220.0,
  "nominal_output_volt": 115.0,
  "nominal_frequency": 60.0,
  "nominal_power": 1200.0,
  "nominal_battery_volt": 12.0,
  "line_sense": "desligada",
  "ic_battery": false,
  "flags": ["REDE_SINCRONIZADA"],
  "alertas": "nenhum",
  "falha": false,
  "status_desc": "REDE (Normal)",
  "status_enum": "NORMAL"
}
```

Campos sem valor não são publicados: `output_amp` e `frequency` sem calibração, `shutdown_timer`
sem desligamento armado e `wakeup_timer`/`nightoff_timer` sem religamento agendado.

Valores possíveis de `status_enum`, do mais grave para o mais leve:

| Valor                 | O que acontece                                            |
| --------------------- | --------------------------------------------------------- |
| `SOBREAQUECIMENTO`    | Desliga em 30 s, sem religar.                             |
| `FALHA_CRITICA`       | Desliga em 30 s, sem religar.                             |
| `BATERIA_CRITICA`     | Desliga em 30 s, sem religar.                             |
| `FALHA`               | Desliga em `SHUTDOWN_DELAY`, sem religar.                 |
| `EM_BATERIA`          | Conta para `SHUTDOWN_AFTER_SECONDS`; desliga e religa com a rede. |
| `AUTOTESTE`           | Nada.                                                     |
| `CARGA_ALTA`          | Só aviso no log.                                          |
| `REDE_INSTAVEL`       | Nada.                                                     |
| `BATERIA_COM_DEFEITO` | Só aviso no log.                                          |
| `NORMAL`              | Nada.                                                     |

Valores possíveis em `flags`: `EM_BATERIA`, `AUTOTESTE`, `SEM_ENTRADA`, `REDE_SINCRONIZADA`,
`CONTROLE_REMOTO`, `ENTRADA_BAIXA`, `ENTRADA_ALTA`, `CARGA_ALTA`, `BATERIA_BAIXA`, `SEM_BATERIA`,
`BATERIA_VELHA`, `MAIS_BATERIA`, `MENOS_BATERIA`, `FALHA_SOBRETEMPERATURA`, `FALHA_FIM_DE_BATERIA`,
`FALHA_SOBRECARGA`, `FALHA_SAIDA_ANORMAL`, `FALHA_CURTO_CIRCUITO`, `FALHA_BATERIA_ANORMAL` e
`FALHA_INVERSOR`.

## Permissão da porta serial

No host, o usuário precisa pertencer ao grupo dono do dispositivo, em geral `dialout` no Debian e
Ubuntu ou `uucp` no Arch:

```bash
ls -l /dev/ttyACM0
sudo usermod -aG dialout $USER
```

No container, a porta é entregue pela diretiva `devices:`, que é suficiente e evita rodar em modo
privilegiado.

## Build local

```bash
./mvnw clean verify
./mvnw spring-boot:run
./mvnw clean package -DskipTests jib:dockerBuild
```

O último comando gera a imagem local `docker.io/edwarddn/joule` sem precisar de Dockerfile.

Para publicar em um registro próprio, ajuste as propriedades `docker.registry` e `docker.namespace`
no `pom.xml` e exporte `DOCKER_REGISTRY_USER` e `DOCKER_REGISTRY_PASSWORD`.

## Contribuindo

Relatos de compatibilidade são muito bem-vindos, tanto dos modelos EASY ainda não testados e de
outras linhas, com os logs em debug (veja [Tem outro modelo?](#tem-outro-modelo)), quanto de outras
plataformas, como macOS e Windows. É assim que a lista de equipamentos e de plataformas cresce.

## Licença

[GPL-3.0](LICENSE). Copyright (C) 2026 Edward.
