#!/usr/bin/env python3
"""
Script de teste em Python para simular o envio de dados de telemetria UDP do Project CARS 2.
Envia datagramas UDP Broadcast na porta 5606 para testar o aplicativo Android HUD.
"""

import socket
import struct
import time
import sys

def build_pcars2_telemetry_packet(packet_num, speed_kmh, rpm, max_rpm, gear, num_gears, throttle_pct, brake_pct):
    # Cria buffer de 1347 bytes preenchido com zeros
    buf = bytearray(1347)
    
    # 1. Base Header (12 bytes)
    # mPacketNumber (0..3 uint32), mCategoryPacketNumber (4..7 uint32)
    struct.pack_into('<II', buf, 0, packet_num, packet_num)
    buf[8] = 0   # mPartialPacketIndex
    buf[9] = 0   # mPartialPacketNumber
    buf[10] = 0  # mPacketType (0 = TelemetryData)
    buf[11] = 2  # mPacketVersion

    # 2. Controls & Fuel
    buf[29] = int(brake_pct * 255) & 0xFF     # sBrake (offset 29)
    buf[30] = int(throttle_pct * 255) & 0xFF  # sThrottle (offset 30)
    
    # sFuelLevel (offset 32 float)
    struct.pack_into('<f', buf, 32, 50.0)

    # 3. Telemetry values
    speed_ms = speed_kmh / 3.6
    struct.pack_into('<f', buf, 36, speed_ms)           # sSpeed (offset 36)
    struct.pack_into('<H', buf, 40, int(rpm) & 0xFFFF) # sRpm (offset 40)
    struct.pack_into('<H', buf, 42, int(max_rpm) & 0xFFFF) # sMaxRpm (offset 42)

    # 4. Marcha (offset 45)
    # High nibble = num_gears (ex: 9), Low nibble = gear (1..9, 0=N, 15=R)
    gear_raw = ((num_gears & 0x0F) << 4) | (gear & 0x0F)
    buf[45] = gear_raw

    return bytes(buf)

def main():
    print("=" * 65)
    print("  SIMULADOR DE TELEMETRIA UDP - PROJECT CARS 2 (Porta 5606)")
    print("=" * 65)
    
    # Se um IP for fornecido como argumento (ex: IP do celular mostrado na tela do app)
    target_ip = sys.argv[1] if len(sys.argv) > 1 else "255.255.255.255"
    target_port = 5606

    # Criar socket UDP
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM, socket.IPPROTO_UDP)
    sock.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)

    print(f"Transmitindo pacotes UDP para {target_ip}:{target_port}...")
    print("Dica: Se o celular não receber via broadcast, passe o IP do celular diretamente:")
    print("      python3 send_telemetry_test.py <IP_DO_CELULAR>\n")
    print("Pressione Ctrl+C para encerrar.\n")

    packet_count = 0
    gear = 1
    speed_kmh = 25.0
    rpm = 2500
    max_rpm = 8000
    num_gears = 9

    try:
        while True:
            packet_count += 1
            
            # Simulação dinâmica: acelera e troca de marcha
            speed_kmh += 1.2
            rpm += 100
            throttle = 0.85
            brake = 0.0
            
            if rpm >= 7200:
                gear += 1
                if gear > 6:
                    gear = 1
                    speed_kmh = 25.0
                rpm = 3000
                print(f"\n--> [TROCA DE MARCHA] Passando para a {gear}ª marcha!")

            packet = build_pcars2_telemetry_packet(
                packet_num=packet_count,
                speed_kmh=speed_kmh,
                rpm=rpm,
                max_rpm=max_rpm,
                gear=gear,
                num_gears=num_gears,
                throttle_pct=throttle,
                brake_pct=brake
            )

            sock.sendto(packet, (target_ip, target_port))

            gear_str = "R" if gear == 15 else ("N" if gear == 0 else f"{gear}ª")
            print(f"\r[Pacote #{packet_count}] Marcha: {gear_str} ({gear}) | Velocidade: {speed_kmh:.1f} km/h | RPM: {rpm}/{max_rpm}", end="")
            sys.stdout.flush()

            time.sleep(0.05) # 20 Hz (20 pacotes por segundo)

    except KeyboardInterrupt:
        print("\n\nSimulação encerrada.")
    finally:
        sock.close()

if __name__ == "__main__":
    main()
