#!/usr/bin/env python3
"""
Simulador e Emulador de Telemetria do Euro Truck Simulator 2 (ETS2).
Envia dados de telemetria simulados de um caminhão em movimento para o hud_relay_server.py
ou diretamente via datagramas UDP na porta 5606 / HTTP REST.
"""

import socket
import json
import time
import sys
import urllib.request

def generate_ets2_payload(packet_count, speed_kmh, rpm, gear, throttle, brake, blinker_left, blinker_right, retarder, cruise_speed, park_brake):
    if gear < 0:
        gear_display = f"R{abs(gear)}"
    elif gear == 0:
        gear_display = "N"
    else:
        gear_display = str(gear)

    return {
        "gameSource": "ETS2",
        "speedKmh": round(speed_kmh, 1),
        "speedMph": round(speed_kmh * 0.621371, 1),
        "rpm": int(rpm),
        "maxRpm": 2500,
        "gear": int(gear),
        "gearDisplay": gear_display,
        "throttle": round(throttle, 2),
        "brake": round(brake, 2),
        "retarder": int(retarder),
        "cruiseControlKmh": int(cruise_speed),
        "blinkerLeft": bool(blinker_left),
        "blinkerRight": bool(blinker_right),
        "parkBrake": bool(park_brake),
        "fuelPct": 0.85,
        "truckModel": "Scania S 730",
        "packetSequence": int(packet_count),
        "isConnected": True,
        "timestamp": int(time.time() * 1000)
    }

def main():
    print("=" * 65)
    print("  SIMULADOR DE TELEMETRIA - EURO TRUCK SIMULATOR 2 (ETS2)")
    print("=" * 65)
    
    target_ip = sys.argv[1] if len(sys.argv) > 1 else "127.0.0.1"
    relay_port = 8088

    print(f"Enviando telemetria simulada do ETS2 para {target_ip}:{relay_port}...")
    print("Pressione Ctrl+C para encerrar.\n")

    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    
    packet_count = 0
    gear = 1
    speed_kmh = 10.0
    rpm = 800
    max_rpm = 2500
    retarder = 0
    cruise_speed = 0
    blinker_left = False
    blinker_right = False
    park_brake = False

    try:
        while True:
            packet_count += 1
            
            # Lógica de simulação de caminhão (600 a 2200 RPM, 1 a 12 marchas)
            if park_brake:
                speed_kmh = 0.0
                rpm = 650
                throttle = 0.0
                brake = 0.0
            else:
                throttle = 0.80
                brake = 0.0
                rpm += 45
                speed_kmh += 0.8

                # Troca de marchas típica de caminhão (troca por volta de 1900-2100 RPM)
                if rpm >= 2000 and gear < 12:
                    gear += 1
                    rpm = 1100
                    print(f"\n--> [ETS2 TROCA DE MARCHA] Subindo para a {gear}ª marcha!")
                elif gear == 12 and speed_kmh >= 85.0:
                    speed_kmh = 85.0
                    rpm = 1450
                    throttle = 0.35
                    cruise_speed = 85

                # Simulação de seta piscando em curvas
                if packet_count % 40 < 20:
                    blinker_left = (gear == 3 or gear == 4)
                    blinker_right = (gear == 8)
                else:
                    blinker_left = False
                    blinker_right = False

            payload = generate_ets2_payload(
                packet_count=packet_count,
                speed_kmh=speed_kmh,
                rpm=rpm,
                gear=gear,
                throttle=throttle,
                brake=brake,
                blinker_left=blinker_left,
                blinker_right=blinker_right,
                retarder=retarder,
                cruise_speed=cruise_speed,
                park_brake=park_brake
            )

            # Enviar via UDP (JSON string) para a porta UDP 5606 do relay server
            json_bytes = json.dumps(payload).encode('utf-8')
            sock.sendto(json_bytes, (target_ip, 5606))

            print(f"\r[Pacote #{packet_count}] Marcha: {payload['gearDisplay']} | Vel: {speed_kmh:.1f} km/h | RPM: {rpm}/{max_rpm} | Setas: L:{int(blinker_left)} R:{int(blinker_right)} | CC: {cruise_speed} km/h", end="")
            sys.stdout.flush()

            time.sleep(0.05) # 20 Hz

    except KeyboardInterrupt:
        print("\n\nSimulação ETS2 encerrada.")
    finally:
        sock.close()

if __name__ == "__main__":
    main()
