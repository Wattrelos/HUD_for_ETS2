# 🚚 Guia de Configuração da Telemetria do Euro Truck Simulator 2 (ETS2)

Este guia ensina como conectar o Euro Truck Simulator 2 (ETS2) ou American Truck Simulator (ATS) ao aplicativo **HUD Mobile Telemetry** usando o plugin nativo SCS Telemetry SDK no Linux e Windows.

---

## 🛠️ 1. Instalação do SCS-SDK-Plugin no ETS2

### 🐧 No Linux (Nativo / Proton Steam)
1. Certifique-se de compilar ou baixar a biblioteca compartilhada do plugin `.so` (ex: `libscs-telemetry.so`).
2. Copie o arquivo `.so` para a pasta de plugins do ETS2 na sua biblioteca da Steam:
   ```bash
   mkdir -p ~/.steam/steam/steamapps/common/Euro\ Truck\ Simulator\ 2/bin/linux_x64/plugins
   cp libscs-telemetry.so ~/.steam/steam/steamapps/common/Euro\ Truck\ Simulator\ 2/bin/linux_x64/plugins/
   ```
3. Ao iniciar o ETS2 pela Steam, o jogo exibirá uma caixa de mensagem informando que um plugin de terceiros foi carregado (clique em **Sim / Aceitar**).

---

### 🪟 No Windows
1. Baixe o plugin `scs-telemetry-server.dll` (ou Funbit ETS2 Telemetry Server).
2. Copie para a pasta de instalação do jogo:
   `C:\Program Files (x86)\Steam\steamapps\common\Euro Truck Simulator 2\bin\win_x64\plugins\`
3. Aceite o aviso de plugin ao iniciar o jogo.

---

## 🚀 2. Executando o Servidor Relay Proxy no PC

No terminal do seu PC, navegue até a pasta do projeto e inicie o servidor relay:

```bash
python3 hud_relay_server.py
```

O servidor detectará o IP da sua máquina local:
```text
=================================================================
  SERVIDOR RELAY PROXY HUD INICIADO COM SUCESSO!
=================================================================
  --> IP para digitar no App Android: 192.168.1.15
  --> URL Web HUD (para abrir no navegador): http://192.168.1.15:8088
  --> WebSocket Endpoint: ws://192.168.1.15:8088/ws
=================================================================
```

---

## 🧪 3. Testando Sem Iniciar o Jogo (Modo Simulação)

Você pode testar todo o fluxo do HUD (velocímetro, setas, piloto automático, trocas de 12 marchas) sem abrir o ETS2 executando o script simulador:

```bash
python3 send_ets2_telemetry_test.py
```

Ou diretamente no aplicativo Android clicando no botão **Play/Simulação (►)** na barra superior.

---

## 📱 4. Conectando o App Mobile

1. Instale o APK gerado (`app-debug.apk`).
2. Abra o aplicativo no seu smartphone Android.
3. Clique no ícone de Engrenagem (⚙️) no canto superior direito.
4. Digite o IP do PC (ex: `192.168.1.15`) e toque em **Conectar**.
5. Coloque o celular na horizontal sobre o painel do seu carro/simulador.
6. Toque no botão de Espelho (⇄) para inverter a tela se desejar refletir a projeção no para-brisa.
