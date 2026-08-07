# ==============================================================================
# DOCUMENTAÇÃO DE INTEGRAÇÃO TÉCNICA: HUD MOBILE PARA PROJECT CARS 2
# ==============================================================================

projeto:
  nome: "pCARS2-HUD-Mobile"
  descricao: "Aplicativo Android nativo para exibição de velocímetro em tempo real com modo espelho (HUD) e arquitetura de servidor Relay Proxy."
  status: "Funcional e Concluído (Fase de Suporte Híbrido WebSocket/UDP)"
  ano: 2026

arquitetura_geral:
  modelo: "Cliente-Servidor Híbrido (Servidor Relay Proxy em Python + App Android OkHttp WebSocket / UDP Direct)"
  fluxo_dados: "O Jogo (PC/Console) envia telemetria UDP na porta 5606. O servidor 'hud_relay_server.py' lê o UDP localmente e retransmite via WebSocket JSON na porta 8088 para o App Android e navegadores Web."
  protocolo_rede: "WebSocket (TCP 8088) / UDP (5606)"
  ordem_dos_bytes: "Little-Endian (Padrão C++ x86/x64)"

componentes_do_sistema:
  origem_dados:
    nome: "Project CARS 2 / Project CARS 1"
    plataformas: ["PC", "Xbox One", "PlayStation 4"]
    frequência_udp: "Configurável no jogo (Recomendado: Taxa 6 ou 9 para ~60Hz)"
  
  servidor_relay_pc:
    tecnologia: "Python 3 (Biblioteca Padrão)"
    arquivo: "hud_relay_server.py"
    responsabilidade: "Escutar porta UDP 5606, converter C++ structs em JSON e transmitir via WebSocket/HTTP na porta 8088."
  
  aplicativo_android:
    tecnologia: "Android Studio / Kotlin / Jetpack Compose"
    componentes_chave:
      - nome: "HUDWebSocketClient"
        responsabilidade: "Conectar via OkHttp WebSocket no IP do PC (porta 8088), mantendo pingInterval a cada 3s e reconexão automática."
      - nome: "ProjectCarsUDPReceiver"
        responsabilidade: "Recepção direta UDP local com suporte a WifiManager.MulticastLock como modo secundário/fallback."
      - nome: "TelemetryPacketDecoder"
        responsabilidade: "Decodificação binária de alta precisão para os formatos de pacote pCARS 1 (1367 bytes) e pCARS 2 (1347 bytes)."
      - nome: "HUDHomeScreen"
        responsabilidade: "Renderização da UI Neon em Jetpack Compose com suporte a inversão horizontal (modo espelho) e diálogo de IP do PC."

especificacoes_de_dados:
  pacote_pCARS2:
    tipo: 0
    tamanho: 1347 bytes
    offsets:
      mPacketNumber: 0 (uint32)
      mPacketType: 10 (uint8, 0 = TelemetryData)
      sBrake: 29 (uint8, 0..255)
      sThrottle: 30 (uint8, 0..255)
      sSpeed: 36 (float 4 bytes, m/s)
      sRpm: 40 (uint16)
      sMaxRpm: 42 (uint16)
      sGearNumGears: 45 (uint8, low 4 bits = sGear, high 4 bits = sNumGears)

  pacote_pCARS1:
    tamanho: 1367 bytes
    offsets:
      mSpeed: 120 (float 4 bytes, m/s)
      mRpm: 124 (uint16)
      mMaxRpm: 126 (uint16)
      mGearNumGears: 128 (uint8, low 4 bits = sGear)

requisitos_infraestrutura:
  rede: "O PC com o servidor relay e o smartphone Android devem estar na mesma rede local Wi-Fi."
  porta_websocket: 8088
  porta_udp_jogo: 5606
