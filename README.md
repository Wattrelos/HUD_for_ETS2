# Project CARS 2 - HUD Mobile Telemetry

![Android](https://img.shields.io/badge/Platform-Android-green.svg)
![Kotlin](https://img.shields.io/badge/Language-Kotlin-blue.svg)
![Python](https://img.shields.io/badge/Server-Python_3.x-yellow.svg)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack_Compose-brightgreen.svg)
![License](https://img.shields.io/badge/License-MIT-orange.svg)

Aplicativo Android nativo de alta performance para exibição de painel **HUD (Head-Up Display)** em tempo real com **modo espelho horizontal**, projetado para refletir a velocidade, rotação (RPM), marcha e pedais do **Project CARS 2 / 1** no para-brisa do seu veículo ou simulador.

---

## 📐 Arquitetura do Sistema

Para superar restrições de redes sem fio (isolamento de AP/roteadores Wi-Fi) e otimizar o consumo de energia dos smartphones Android, o projeto utiliza uma arquitetura híbrida de **Servidor Relay (Proxy no PC)** e **Cliente WebSocket / UDP**:

```
+---------------------+           UDP (5606)           +----------------------------+
|   Project CARS 2    | -----------------------------> |    hud_relay_server.py     |
| (Jogo no PC/Console)|                                |  (Servidor Relay no PC)    |
+---------------------+                                +----------------------------+
                                                                     |
                                                          WebSocket / HTTP (8088)
                                                                     v
                                                       +----------------------------+
                                                       |     Smartphone Android     |
                                                       |   App HUD (Jetpack Compose)|
                                                       +----------------------------+
                                                                     |
                                                       (Também acessível na Web)
                                                       http://<IP_DO_PC>:8088
```

### Por que usar o Servidor Relay Proxy?
- **Imunidade a Filtros de Rede**: Evita o bloqueio de pacotes UDP Broadcast que ocorre em diversos roteadores Wi-Fi ou devido a restrições de economia de bateria do Android (Multicast Lock).
- **Conexão Estável e Contínua**: Transmissão em JSON via WebSocket (`ws://<IP_DO_PC>:8088/ws`) com heartbeat `pingInterval` a cada 3s e reconexão automática.
- **Web HUD Integrado**: Permite usar qualquer navegador de smartphone, tablet ou PC acessando `http://<IP_DO_PC>:8088`.

---

## ⚡ Funcionalidades do Aplicativo Mobile

- 🏎️ **Velocímetro Digital Neon**: Exibição em **KM/H** ou **MPH**.
- ⚙️ **Indicador de Marcha em Tempo Real**: Leitura precisa de Ré (`R`), Neutro (`N`) e marchas de `1` a `14`.
- 📊 **Tacômetro Dinâmico (RPM)**: Barra de iluminação neon estilo F1 com alerta visual em alta rotação.
- 🛞 **Pedais de Freio e Acelerador**: Barras de progresso com porcentagem de acionamento dos pedais.
- 🪞 **Modo Espelho (HUD Mirroring)**: Inversão horizontal da tela para projeção limpa no para-brisa.
- 💻 **Configuração Fácil de IP**: Diálogo integrado para inserir o IP do servidor PC com salvamento automático nas preferências.
- 🎮 **Modo Simulação (Mock)**: Gerador dinâmico de telemetria integrado para testes sem necessidade de estar no jogo.

---

## 🛠️ Especificação de Decodificação do Protocolo UDP

### Project CARS 2 (1347 bytes - Pacote Tipo 0 `sTelemetryData`)
- **Header Base (12 bytes)**:
  - `mPacketNumber`: Bytes `0..3` (uint32)
  - `mPacketType`: Byte `10` (uint8, `0` = Telemetry)
- **Variáveis de Telemetria**:
  - `sBrake`: Byte `29` (uint8, 0..255)
  - `sThrottle`: Byte `30` (uint8, 0..255)
  - `sSpeed`: Bytes `36..39` (Float Little-Endian, m/s)
  - `sRpm`: Bytes `40..41` (uint16 Little-Endian)
  - `sMaxRpm`: Bytes `42..43` (uint16 Little-Endian)
  - `sGearNumGears`: Byte `45` (uint8):
    - **Marcha Atual (`sGear`)**: Bits `0..3` (`gear and 0x0F`)
    - **Total de Marchas (`sNumGears`)**: Bits `4..7` (`(gear and 0xF0) >> 4`)

### Project CARS 1 (1367 bytes)
- `mSpeed`: Bytes `120..123` (Float m/s)
- `mRpm`: Bytes `124..125` (uint16)
- `mMaxRpm`: Bytes `126..127` (uint16)
- `mGearNumGears`: Byte `128` (`gear and 0x0F`)

---

## 🚀 Como Executar

### 1. No PC (Onde o jogo está instalado)
Execute o servidor relay autônomo (não requer bibliotecas de terceiros, usa apenas Python 3 nativo):

```bash
python3 hud_relay_server.py
```

O terminal exibirá o IP local da sua máquina:
```text
=================================================================
  SERVIDOR RELAY PROXY HUD INICIADO COM SUCESSO!
=================================================================
  --> IP para digitar no App Android: 192.168.1.15
  --> URL Web HUD (para abrir no navegador): http://192.168.1.15:8088
  --> WebSocket Endpoint: ws://192.168.1.15:8088/ws
=================================================================
```

### 2. No Aplicativo Android
1. Instale e abra o app no celular.
2. Clique no botão de **Engrenagem** no topo superior direito.
3. Digite o IP do servidor exibido no terminal do PC (ex: `192.168.1.15`) e clique em **Conectar**.

---

## 🧪 Scripts de Testes Incluídos

- **[hud_relay_server.py](file:///home/kiruma/AndroidStudioProjects/HUD/hud_relay_server.py)**: Servidor Relay Proxy HTTP/WebSocket (porta 8088) e escuta UDP (porta 5606).
- **[send_telemetry_test.py](file:///home/kiruma/AndroidStudioProjects/HUD/send_telemetry_test.py)**: Gerador/emulador de pacotes UDP do Project CARS 2 com troca dinâmica de marchas.
  ```bash
  python3 send_telemetry_test.py
  ```
- **[receive_telemetry_test.py](file:///home/kiruma/AndroidStudioProjects/HUD/receive_telemetry_test.py)**: Sniffer de dados UDP na porta 5606 para diagnosticar pacotes vindos do jogo.
  ```bash
  python3 receive_telemetry_test.py
  ```

---

## 📂 Estrutura do Projeto

```text
├── app/                              # Aplicativo Android Nativo
│   ├── src/main/java/com/telemetry/hud/
│   │   ├── MainActivity.kt           # Activity principal e gerenciador de estado
│   │   ├── ProjectCarsUDPReceiver.kt # Escuta UDP com WifiManager.MulticastLock
│   │   ├── data/
│   │   │   ├── HUDWebSocketClient.kt # Cliente OkHttp WebSocket com auto-reconnect
│   │   │   ├── TelemetryData.kt      # Data model da telemetria
│   │   │   ├── TelemetryPacketDecoder.kt # Decodificador binário pCARS 1 e 2
│   │   │   └── MockTelemetryProvider.kt  # Simulador interno (Mock)
│   │   └── ui/
│   │       ├── HUDHomeScreen.kt      # Interface Compose em modo Neon & Mirror
│   │       └── theme/                # Sistema de temas e cores Neon
├── docs/                             # Documentação técnica detalhada
├── hud_relay_server.py               # Servidor Relay Proxy (Python 3)
├── send_telemetry_test.py            # Emulador UDP para testes
└── receive_telemetry_test.py         # Sniffer UDP para testes
```

---

## 📄 Licença
Este projeto é de código aberto sob a licença [MIT](LICENSE).
