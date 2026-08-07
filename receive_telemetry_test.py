#!/usr/bin/env python3
"""
Script de teste em Python para capturar e decodificar dados de telemetria UDP (Porta 5606).
Escuta na porta 5606 e exibe os pacotes recebidos do jogo ou do simulador.
"""

import socket
import struct
import sys

def decode_pcars2_packet(data):
    size = len(data)
    if size < 46:
        return f"Pacote curto ({size} bytes)"

    # Little-endian
    packet_number = struct.unpack_from('<I', data, 0)[0]
    packet_type = data[10] if size > 10 else -1

    if size >= 1340 and packet_type == 0:
        # Protocolo Project CARS 2 (1347 bytes)
        brake = data[29] / 255.0
        throttle = data[30] / 255.0
        speed_ms = struct.unpack_from('<f', data, 36)[0]
        speed_kmh = speed_ms * 3.6
        rpm = struct.unpack_from('<H', data, 40)[0]
        max_rpm = struct.unpack_from('<H', data, 42)[0]
        
        gear_raw = data[45]
        gear = gear_raw & 0x0F
        num_gears = (gear_raw & 0xF0) >> 4

        gear_str = "R" if gear == 15 else ("N" if gear == 0 else f"{gear}ª")

        return (
            f"pCARS2 Telemetria | Pacote #{packet_number} | "
            f"Marcha: {gear_str} ({gear}/{num_gears}) | "
            f"Velocidade: {speed_kmh:.1f} Km/h | "
            f"RPM: {rpm}/{max_rpm} | "
            f"Acelerador: {int(throttle*100)}% | Freio: {int(brake*100)}%"
        )
    elif size >= 1360:
        # Protocolo Project CARS 1 (1367 bytes)
        speed_ms = struct.unpack_from('<f', data, 120)[0]
        rpm = struct.unpack_from('<H', data, 124)[0]
        max_rpm = struct.unpack_from('<H', data, 126)[0]
        gear = data[128] & 0x0F
        gear_str = "R" if gear == 15 else ("N" if gear == 0 else f"{gear}ª")
        
        return (
            f"pCARS1 Telemetria | "
            f"Marcha: {gear_str} | "
            f"Velocidade: {speed_ms*3.6:.1f} Km/h | "
            f"RPM: {rpm}/{max_rpm}"
        )
    else:
        return f"Pacote Tipo {packet_type} ({size} bytes)"

def main():
    print("=" * 65)
    print("  RECEPTOR DE TELEMETRIA UDP - SNIFFER (Porta 5606)")
    print("=" * 65)

    listen_port = 5606
    listen_ip = "0.0.0.0"

    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM, socket.IPPROTO_UDP)
    
    # Permitir reuso de porta
    try:
        sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        if hasattr(socket, 'SO_REUSEPORT'):
            sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEPORT, 1)
    except Exception as e:
        pass

    try:
        sock.bind((listen_ip, listen_port))
    except Exception as e:
        print(f"Erro ao vincular à porta {listen_port}: {e}")
        sys.exit(1)

    print(f"Aguardando pacotes UDP na porta {listen_port}...")
    print("Execute o simulador ou inicie o jogo para testar a recepção.")
    print("Pressione Ctrl+C para encerrar.\n")

    count = 0
    try:
        while True:
            data, addr = sock.recvfrom(2048)
            count += 1
            info = decode_pcars2_packet(data)
            print(f"[{count}] De {addr[0]}:{addr[1]} -> {info}")
    except KeyboardInterrupt:
        print("\n\nCaptura encerrada.")
    finally:
        sock.close()

if __name__ == "__main__":
    main()
