# Guia de Manutenção e Extensão do Projeto HUD

Este documento descreve como retomar o desenvolvimento, testar e expandir os componentes do **Project CARS 2 HUD Mobile**.

---

## 🛠️ Como Retomar o Projeto no Futuro

### 1. Iniciar o Servidor Relay no PC
No terminal do seu PC/computador onde o jogo roda:
```bash
python3 hud_relay_server.py
```
Isso iniciará:
- O receptor UDP na porta **`5606`**.
- O servidor HTTP/WebSocket na porta **`8088`**.

### 2. Abrir o Projeto no Android Studio
- Abra a pasta `/home/kiruma/AndroidStudioProjects/HUD` no Android Studio.
- Execute o aplicativo no seu dispositivo físico ou emulação (`./gradlew assembleDebug`).
- Se o IP do seu computador mudar, clique no ícone de engrenagem no topo do app e digite o novo IP.

---

## 🧪 Comandos Úteis de Teste

### Testar a Decodificação Unitária em Kotlin
```bash
./gradlew test
```

### Simular Envio de Pacotes UDP sem Abrir o Jogo
```bash
python3 send_telemetry_test.py
```

### Escutar Pacotes UDP da Rede (Sniffer)
```bash
python3 receive_telemetry_test.py
```

### Abrir o Web HUD no Navegador
Acesse `http://<IP_DO_PC>:8088` no navegador do celular ou PC.

---

## 📌 Histórico de Problemas Resolvidos ("Memória do Projeto")

1. **Bloqueio de Pacotes Broadcast pelo Android**:
   - *Sintoma*: O celular não recebia pacotes UDP enviados via broadcast.
   - *Solução*: Implementado o `WifiManager.MulticastLock` no Android e criada a arquitetura de **Servidor Relay Proxy WebSocket** na porta 8088, eliminando a dependência de pacotes UDP Broadcast na rede Wi-Fi.

2. **Indicador de Marcha travado em 9**:
   - *Sintoma*: Trocar de 3ª para 4ª marcha continuava exibindo 9 na tela.
   - *Solução*: O byte `sGearNumGears` do pCARS 2 (offset 45) contém o total de marchas nos 4 bits superiores e a marcha atual nos 4 bits inferiores. O decodificador foi corrigido para extrair `gearRaw and 0x0F`.

3. **Queda de Conexão após 5 Segundos**:
   - *Sintoma*: O WebSocket conectava mas caía exatamente após 5 segundos.
   - *Solução*: O servidor Python aplicava `client_sock.settimeout(5.0)` na requisição HTTP. Foi adicionado `client_sock.settimeout(None)` após o handshake do WebSocket e configurado `.pingInterval(3, TimeUnit.SECONDS)` no OkHttp Android.