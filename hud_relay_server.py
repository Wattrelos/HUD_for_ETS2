#!/usr/bin/env python3
"""
Servidor Relay Proxy de Telemetria - Project CARS 2 / 1
Captura dados UDP locais na porta 5606 e os retransmite via WebSocket/HTTP na porta 8080.
Funciona em qualquer plataforma (Windows, Linux, macOS) usando apenas a biblioteca padrão do Python.
"""

import socket
import struct
import json
import threading
import time
import base64
import hashlib
from http.server import HTTPServer, BaseHTTPRequestHandler
import sys

# Estado global da telemetria
latest_telemetry = {
    "gameSource": "ETS2",
    "speedKmh": 0.0,
    "speedMph": 0.0,
    "rpm": 0,
    "maxRpm": 2500,
    "gear": 0,
    "gearDisplay": "N",
    "throttle": 0.0,
    "brake": 0.0,
    "retarder": 0,
    "cruiseControlKmh": 0,
    "blinkerLeft": False,
    "blinkerRight": False,
    "parkBrake": False,
    "fuelPct": 1.0,
    "truckModel": "Euro Truck 2",
    "packetSequence": 0,
    "isConnected": False,
    "timestamp": 0
}
telemetry_lock = threading.Lock()
websocket_clients = set()
ws_clients_lock = threading.Lock()

def decode_udp_packet(bytes_data):
    size = len(bytes_data)
    if size == 0:
        return None

    # Tenta decodificar como pacote JSON do ETS2
    if bytes_data.startswith(b'{'):
        try:
            json_str = bytes_data.decode('utf-8', errors='ignore')
            data = json.loads(json_str)
            if "speedKmh" in data or "gearDisplay" in data or "gameSource" in data:
                data["isConnected"] = True
                data["timestamp"] = int(time.time() * 1000)
                return data
        except Exception:
            pass

    if size < 135:
        return None

    try:
        if size >= 1360:
            # --- PROTOCOLO PROJECT CARS 1 (1367 BYTES) ---
            packet_num = struct.unpack_from('<H', bytes_data, 0)[0]
            speed_ms = struct.unpack_from('<f', bytes_data, 120)[0]
            rpm = struct.unpack_from('<H', bytes_data, 124)[0]
            max_rpm_raw = struct.unpack_from('<H', bytes_data, 126)[0]
            max_rpm = max_rpm_raw if max_rpm_raw > 0 else 7000

            gear_byte = bytes_data[128]
            gear_index = gear_byte & 0x0F
            throttle_raw = bytes_data[6]
            brake_raw = bytes_data[7]
        else:
            # --- PROTOCOLO PROJECT CARS 2 V2 (1347 BYTES - TYPE 0) ---
            packet_num = struct.unpack_from('<I', bytes_data, 0)[0]
            packet_type = bytes_data[10] if size > 10 else -1
            if packet_type != 0:
                return None

            brake_raw = bytes_data[29]
            throttle_raw = bytes_data[30]
            speed_ms = struct.unpack_from('<f', bytes_data, 36)[0]
            rpm = struct.unpack_from('<H', bytes_data, 40)[0]
            max_rpm_raw = struct.unpack_from('<H', bytes_data, 42)[0]
            max_rpm = max_rpm_raw if max_rpm_raw > 0 else 7000

            gear_raw = bytes_data[45]
            gear_index = gear_raw & 0x0F

        speed_kmh = max(0.0, speed_ms * 3.6)
        speed_mph = max(0.0, speed_ms * 2.23694)

        if gear_index == 15:
            gear_display = "R"
        elif gear_index == 0:
            gear_display = "N"
        else:
            gear_display = str(gear_index)

        return {
            "gameSource": "PCARS",
            "speedKmh": round(speed_kmh, 1),
            "speedMph": round(speed_mph, 1),
            "rpm": int(rpm),
            "maxRpm": int(max_rpm),
            "gear": int(gear_index),
            "gearDisplay": gear_display,
            "throttle": round(brake_raw / 255.0, 2),
            "brake": round(throttle_raw / 255.0, 2),
            "retarder": 0,
            "cruiseControlKmh": 0,
            "blinkerLeft": False,
            "blinkerRight": False,
            "parkBrake": False,
            "fuelPct": 1.0,
            "truckModel": "",
            "packetSequence": int(packet_num),
            "isConnected": True,
            "timestamp": int(time.time() * 1000)
        }
    except Exception as e:
        return None

def udp_listener_thread(port=5606):
    global latest_telemetry
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        if hasattr(socket, 'SO_REUSEPORT'):
            sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEPORT, 1)
    except Exception:
        pass

    sock.bind(("0.0.0.0", port))
    print(f"[UDP Listener] Escutando porta UDP {port}...")

    last_received_time = time.time()

    while True:
        try:
            sock.settimeout(1.0)
            data, addr = sock.recvfrom(2048)
            decoded = decode_udp_packet(data)
            if decoded:
                last_received_time = time.time()
                with telemetry_lock:
                    latest_telemetry = decoded
                broadcast_ws_message(json.dumps(decoded))
        except socket.timeout:
            # Check watchdog timeout (2.5s)
            if time.time() - last_received_time > 2.5:
                with telemetry_lock:
                    if latest_telemetry["isConnected"]:
                        latest_telemetry["isConnected"] = False
                        broadcast_ws_message(json.dumps(latest_telemetry))
        except Exception as e:
            time.sleep(0.1)

def broadcast_ws_message(message_str):
    with ws_clients_lock:
        to_remove = set()
        for client_sock in websocket_clients:
            try:
                frame = encode_ws_frame(message_str)
                client_sock.sendall(frame)
            except Exception:
                to_remove.add(client_sock)
        for dead in to_remove:
            websocket_clients.remove(dead)

def encode_ws_frame(payload_str):
    payload_bytes = payload_str.encode('utf-8')
    length = len(payload_bytes)
    header = bytearray()
    header.append(0x81) # FIN + Text frame
    if length <= 125:
        header.append(length)
    elif length <= 65535:
        header.append(126)
        header.extend(struct.pack('>H', length))
    else:
        header.append(127)
        header.extend(struct.pack('>Q', length))
    return bytes(header + payload_bytes)

def perform_ws_handshake(request_headers, sock):
    key = None
    for line in request_headers.split('\r\n'):
        if line.lower().startswith('sec-websocket-key:'):
            key = line.split(':', 1)[1].strip()
            break
    if not key:
        return False

    magic = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
    sha1 = hashlib.sha1((key + magic).encode('utf-8')).digest()
    accept_val = base64.b64encode(sha1).decode('utf-8')

    response = (
        "HTTP/1.1 101 Switching Protocols\r\n"
        "Upgrade: websocket\r\n"
        "Connection: Upgrade\r\n"
        f"Sec-WebSocket-Accept: {accept_val}\r\n\r\n"
    )
    sock.sendall(response.encode('utf-8'))
    return True

HTML_PAGE = """<!DOCTYPE html>
<html lang="pt-BR">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>ETS2 / PCARS Telemetry HUD</title>
    <style>
        body { background: #070c14; color: #fff; font-family: monospace; text-align: center; margin: 0; padding: 20px; }
        .status { padding: 8px 16px; border-radius: 20px; display: inline-block; font-weight: bold; margin-bottom: 15px; background: #101926; border: 1px solid #00f2fe; color: #00f2fe; }
        .truck-info { color: #8a99ad; font-size: 14px; margin-bottom: 10px; font-weight: bold; }
        .blinkers { font-size: 32px; margin: 10px 0; }
        .blinker { opacity: 0.2; transition: opacity 0.1s; display: inline-block; margin: 0 20px; color: #ffd166; }
        .blinker.active { opacity: 1; text-shadow: 0 0 15px #ffd166; }
        .speed { font-size: 80px; font-weight: bold; color: #fff; margin: 10px 0; text-shadow: 0 0 20px #00f2fe; }
        .unit { font-size: 24px; color: #00f2fe; letter-spacing: 2px; }
        .gear-box { display: inline-block; padding: 15px 35px; background: #101926; border: 2px solid #00f2fe; border-radius: 20px; margin: 10px; }
        .gear-title { color: #8a99ad; font-size: 14px; }
        .gear-value { font-size: 54px; font-weight: bold; }
        .dashboard-icons { margin: 15px 0; display: flex; justify-content: center; gap: 15px; }
        .icon-badge { padding: 6px 12px; border-radius: 12px; background: #101926; border: 1px solid #333; font-size: 12px; color: #666; font-weight: bold; }
        .icon-badge.active-green { border-color: #34c759; color: #34c759; text-shadow: 0 0 8px #34c759; }
        .icon-badge.active-yellow { border-color: #ffd166; color: #ffd166; text-shadow: 0 0 8px #ffd166; }
        .icon-badge.active-red { border-color: #ff453a; color: #ff453a; text-shadow: 0 0 8px #ff453a; }
        .bar-container { width: 85%; max-width: 500px; margin: 20px auto; background: #101926; border-radius: 10px; height: 24px; overflow: hidden; border: 1px solid #333; }
        .bar-fill { height: 100%; background: linear-gradient(90deg, #4facfe, #00f2fe, #ffd166, #ff453a); width: 0%; transition: width 0.05s; }
    </style>
</head>
<body>
    <div id="status" class="status">Conectando ao Relay...</div>
    <div id="truckInfo" class="truck-info">Euro Truck Simulator 2</div>
    <div class="blinkers">
        <span id="bLeft" class="blinker">⬅️</span>
        <span id="bRight" class="blinker">➡️</span>
    </div>
    <div>
        <div class="gear-box">
            <div class="gear-title">MARCHA</div>
            <div id="gear" class="gear-value">N</div>
        </div>
    </div>
    <div id="speed" class="speed">0</div>
    <div class="unit">KM/H</div>

    <div class="dashboard-icons">
        <div id="ccBadge" class="icon-badge">CC OFF</div>
        <div id="retBadge" class="icon-badge">RET 0</div>
        <div id="pbBadge" class="icon-badge">(P) FREIO</div>
    </div>

    <div class="bar-container">
        <div id="rpmBar" class="bar-fill"></div>
    </div>
    <div id="rpmText">RPM: 0 / 2500</div>

    <script>
        const wsUri = "ws://" + location.host + "/ws";
        const ws = new WebSocket(wsUri);
        const statusEl = document.getElementById("status");
        const truckInfoEl = document.getElementById("truckInfo");
        const speedEl = document.getElementById("speed");
        const gearEl = document.getElementById("gear");
        const rpmBarEl = document.getElementById("rpmBar");
        const rpmTextEl = document.getElementById("rpmText");
        const bLeftEl = document.getElementById("bLeft");
        const bRightEl = document.getElementById("bRight");
        const ccBadgeEl = document.getElementById("ccBadge");
        const retBadgeEl = document.getElementById("retBadge");
        const pbBadgeEl = document.getElementById("pbBadge");

        ws.onopen = () => { statusEl.innerText = "WEBSOCKET ETS2 CONECTADO"; statusEl.style.borderColor = "#34c759"; statusEl.style.color = "#34c759"; };
        ws.onclose = () => { statusEl.innerText = "DESCONECTADO"; statusEl.style.borderColor = "#ff453a"; statusEl.style.color = "#ff453a"; };
        ws.onmessage = (event) => {
            const data = JSON.parse(event.data);
            speedEl.innerText = Math.round(data.speedKmh);
            gearEl.innerText = data.gearDisplay;
            if (data.truckModel) truckInfoEl.innerText = data.truckModel;

            const maxRpm = data.maxRpm || 2500;
            const pct = Math.min(100, Math.max(0, (data.rpm / maxRpm) * 100));
            rpmBarEl.style.width = pct + "%";
            rpmTextEl.innerText = "RPM: " + data.rpm + " / " + maxRpm;

            // Setas
            if (data.blinkerLeft) bLeftEl.classList.add("active"); else bLeftEl.classList.remove("active");
            if (data.blinkerRight) bRightEl.classList.add("active"); else bRightEl.classList.remove("active");

            // Piloto Automático
            if (data.cruiseControlKmh > 0) {
                ccBadgeEl.innerText = "CC " + data.cruiseControlKmh + " KM/H";
                ccBadgeEl.className = "icon-badge active-green";
            } else {
                ccBadgeEl.innerText = "CC OFF";
                ccBadgeEl.className = "icon-badge";
            }

            // Retarder
            if (data.retarder > 0) {
                retBadgeEl.innerText = "RET " + data.retarder;
                retBadgeEl.className = "icon-badge active-yellow";
            } else {
                retBadgeEl.innerText = "RET 0";
                retBadgeEl.className = "icon-badge";
            }

            // Freio de mão
            if (data.parkBrake) {
                pbBadgeEl.className = "icon-badge active-red";
            } else {
                pbBadgeEl.className = "icon-badge";
            }
        };
    </script>
</body>
</html>
"""

def get_local_ip():
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.connect(("8.8.8.8", 80))
        ip = s.getsockname()[0]
        s.close()
        return ip
    except Exception:
        return "127.0.0.1"

def handle_client_connection(client_sock, client_addr):
    try:
        client_sock.settimeout(5.0)
        request = client_sock.recv(4096).decode('utf-8', errors='ignore')
        if not request:
            client_sock.close()
            return

        lines = request.split('\r\n')
        first_line = lines[0] if lines else ""

        if "Upgrade: websocket" in request or "upgrade: websocket" in request:
            if perform_ws_handshake(request, client_sock):
                with ws_clients_lock:
                    websocket_clients.add(client_sock)
                # Enviar estado inicial
                with telemetry_lock:
                    client_sock.sendall(encode_ws_frame(json.dumps(latest_telemetry)))
                
                # Remover o timeout de 5s para que o WebSocket permaneça ativo indefinidamente
                client_sock.settimeout(None)
                
                # Manter conexão aberta lendo pings ou dados do cliente
                while True:
                    try:
                        data = client_sock.recv(1024)
                        if not data:
                            break
                    except Exception:
                        break
        elif "GET /api/telemetry" in first_line:
            with telemetry_lock:
                body = json.dumps(latest_telemetry).encode('utf-8')
            resp = (
                "HTTP/1.1 200 OK\r\n"
                "Content-Type: application/json\r\n"
                "Access-Control-Allow-Origin: *\r\n"
                f"Content-Length: {len(body)}\r\n\r\n"
            ).encode('utf-8') + body
            client_sock.sendall(resp)
            client_sock.close()
        else:
            # Serve Web HUD HTML
            body = HTML_PAGE.encode('utf-8')
            resp = (
                "HTTP/1.1 200 OK\r\n"
                "Content-Type: text/html; charset=utf-8\r\n"
                f"Content-Length: {len(body)}\r\n\r\n"
            ).encode('utf-8') + body
            client_sock.sendall(resp)
            client_sock.close()
    except Exception:
        try:
            client_sock.close()
        except Exception:
            pass
    finally:
        with ws_clients_lock:
            if client_sock in websocket_clients:
                websocket_clients.remove(client_sock)

def http_ws_server_thread(port=8088):
    server_sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    try:
        server_sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    except Exception:
        pass
    server_sock.bind(("0.0.0.0", port))
    server_sock.listen(10)
    
    local_ip = get_local_ip()
    print("=" * 65)
    print(f"  SERVIDOR RELAY PROXY HUD INICIADO COM SUCESSO!")
    print("=" * 65)
    print(f"  --> IP para digitar no App Android: {local_ip}")
    print(f"  --> URL Web HUD (para abrir no navegador): http://{local_ip}:{port}")
    print(f"  --> WebSocket Endpoint: ws://{local_ip}:{port}/ws")
    print("=" * 65 + "\n")

    while True:
        try:
            client_sock, client_addr = server_sock.accept()
            t = threading.Thread(target=handle_client_connection, args=(client_sock, client_addr), daemon=True)
            t.start()
        except Exception as e:
            time.sleep(0.1)

def main():
    t_udp = threading.Thread(target=udp_listener_thread, daemon=True)
    t_udp.start()

    t_http = threading.Thread(target=http_ws_server_thread, daemon=True)
    t_http.start()

    try:
        while True:
            time.sleep(1)
    except KeyboardInterrupt:
        print("\nServidor Relay encerrado.")

if __name__ == "__main__":
    main()
