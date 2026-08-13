package com.telemetry.hud.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telemetry.hud.data.TelemetryData

// Paleta Neon HUD
private val DarkBg = Color(0xFF070C14)
private val CardBg = Color(0xFF101926)
private val NeonCyan = Color(0xFF00F2FE)
private val NeonBlue = Color(0xFF4FACFE)
private val NeonYellow = Color(0xFFFFD166)
private val NeonRed = Color(0xFFFF453A)
private val NeonGreen = Color(0xFF34C759)
private val TextMuted = Color(0xFF8A99AD)

@Composable
fun HUDHomeScreen(
    telemetryData: TelemetryData,
    deviceIp: String = "0.0.0.0",
    serverIp: String = "192.168.1.15",
    isWsConnected: Boolean = false,
    isMirrorMode: Boolean,
    isUseMph: Boolean,
    isSimulationMode: Boolean,
    onServerIpChanged: (String) -> Unit = {},
    onToggleMirrorMode: () -> Unit,
    onToggleUnit: () -> Unit,
    onToggleSimulation: () -> Unit
) {
    var showIpDialog by remember { mutableStateOf(false) }

    if (showIpDialog) {
        ServerIpDialog(
            currentIp = serverIp,
            onDismiss = { showIpDialog = false },
            onConfirm = { newIp ->
                onServerIpChanged(newIp)
                showIpDialog = false
            }
        )
    }

    // Aplicar efeito de espelhamento horizontal para refletir no para-brisa
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBg)
            .graphicsLayer {
                scaleX = if (isMirrorMode) -1f else 1f
            }
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Barra Superior - Status e Controles
            HUDTopBar(
                telemetryData = telemetryData,
                deviceIp = deviceIp,
                serverIp = serverIp,
                isWsConnected = isWsConnected,
                isMirrorMode = isMirrorMode,
                isUseMph = isUseMph,
                isSimulationMode = isSimulationMode,
                onOpenIpDialog = { showIpDialog = true },
                onToggleMirrorMode = onToggleMirrorMode,
                onToggleUnit = onToggleUnit,
                onToggleSimulation = onToggleSimulation
            )

            // Seção Central - Velocímetro Digital e Marcha
            HUDMainDisplay(
                telemetryData = telemetryData,
                isUseMph = isUseMph
            )

            // Seção Inferior - Tacômetro (RPM) e Pedais
            HUDBottomTelemetry(
                telemetryData = telemetryData
            )
        }
    }
}

@Composable
private fun HUDTopBar(
    telemetryData: TelemetryData,
    deviceIp: String,
    serverIp: String,
    isWsConnected: Boolean,
    isMirrorMode: Boolean,
    isUseMph: Boolean,
    isSimulationMode: Boolean,
    onOpenIpDialog: () -> Unit,
    onToggleMirrorMode: () -> Unit,
    onToggleUnit: () -> Unit,
    onToggleSimulation: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Status da Conexão
        val statusColor = when {
            isSimulationMode -> NeonYellow
            isWsConnected -> NeonGreen
            telemetryData.isConnected -> NeonCyan
            else -> NeonRed
        }

        val statusText = when {
            isSimulationMode -> "MOCK SIMULADOR"
            isWsConnected -> "RELAY WEBSOCKET LIVE"
            telemetryData.isConnected -> "UDP DIRECT LIVE"
            else -> "PC SERVER: $serverIp"
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(CardBg)
                .border(1.dp, statusColor.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = statusText,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }

        // Botões de Ação (IP Server, Mirror, Unidade, Simulação)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Configurar IP do PC
            IconButton(
                onClick = onOpenIpDialog,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(CardBg)
                    .border(1.dp, NeonCyan.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Configurar IP do PC",
                    tint = NeonCyan
                )
            }

            // Alternar Unidade (Km/h / MPH)
            IconButton(
                onClick = onToggleUnit,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isUseMph) NeonBlue.copy(alpha = 0.2f) else CardBg)
                    .border(1.dp, NeonBlue.copy(alpha = 0.5f), CircleShape)
            ) {
                Text(
                    text = if (isUseMph) "MPH" else "KM/H",
                    color = NeonCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Alternar Modo Simulação
            IconButton(
                onClick = onToggleSimulation,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isSimulationMode) NeonYellow.copy(alpha = 0.2f) else CardBg)
                    .border(1.dp, NeonYellow.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(
                    imageVector = if (isSimulationMode) Icons.Default.Refresh else Icons.Default.PlayArrow,
                    contentDescription = "Simulação",
                    tint = if (isSimulationMode) NeonYellow else Color.White
                )
            }

            // Alternar Espelho HUD
            IconButton(
                onClick = onToggleMirrorMode,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isMirrorMode) NeonCyan.copy(alpha = 0.3f) else CardBg)
                    .border(1.dp, NeonCyan, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Flip,
                    contentDescription = "Modo Espelho HUD",
                    tint = NeonCyan
                )
            }
        }
    }
}

@Composable
private fun ServerIpDialog(
    currentIp: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var ipInput by remember { mutableStateOf(currentIp) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "IP do Servidor PC (Relay)",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column {
                Text(
                    text = "Digite o endereço IP exibido ao rodar hud_relay_server.py no seu PC:",
                    color = TextMuted,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = ipInput,
                    onValueChange = { ipInput = it },
                    label = { Text("IP do PC (ex: 192.168.1.15)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = TextMuted,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(ipInput.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
            ) {
                Text("Conectar", color = DarkBg, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextMuted)
            }
        },
        containerColor = CardBg
    )
}

@Composable
private fun HUDMainDisplay(
    telemetryData: TelemetryData,
    isUseMph: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        // Modelo do Caminhão / Jogo
        if (telemetryData.truckModel.isNotEmpty()) {
            Text(
                text = telemetryData.truckModel.uppercase(),
                color = TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 2.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        // Setas do Caminhão (Left / Right Blinkers)
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .padding(vertical = 4.dp)
        ) {
            val blinkerLeftColor = if (telemetryData.blinkerLeft) NeonYellow else TextMuted.copy(alpha = 0.2f)
            val blinkerRightColor = if (telemetryData.blinkerRight) NeonYellow else TextMuted.copy(alpha = 0.2f)

            Text(
                text = "⬅",
                color = blinkerLeftColor,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.shadow(if (telemetryData.blinkerLeft) 12.dp else 0.dp, ambientColor = NeonYellow, spotColor = NeonYellow)
            )

            // Indicadores de Painel (CC, Retarder, Freio de Mão, Combustível)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // CC (Piloto Automático)
                if (telemetryData.cruiseControlKmh > 0) {
                    BadgeIndicator(
                        label = "CC ${telemetryData.cruiseControlKmh}",
                        color = NeonGreen
                    )
                }

                // Retarder
                if (telemetryData.retarderLevel > 0) {
                    BadgeIndicator(
                        label = "RET ${telemetryData.retarderLevel}",
                        color = NeonYellow
                    )
                }

                // Freio de Estacionamento
                if (telemetryData.parkBrake) {
                    BadgeIndicator(
                        label = "(P) FREIO",
                        color = NeonRed
                    )
                }

                // Combustível
                BadgeIndicator(
                    label = "⛽ ${(telemetryData.fuelPct * 100).toInt()}%",
                    color = NeonCyan
                )
            }

            Text(
                text = "➔",
                color = blinkerRightColor,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.shadow(if (telemetryData.blinkerRight) 12.dp else 0.dp, ambientColor = NeonYellow, spotColor = NeonYellow)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Marcha Atual (Gear Display)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(110.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                NeonBlue.copy(alpha = 0.2f),
                                CardBg
                            )
                        )
                    )
                    .border(2.dp, NeonCyan.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "MARCHA",
                        color = TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = telemetryData.gearDisplay,
                        color = when {
                            telemetryData.gearDisplay.startsWith("R") -> NeonRed
                            telemetryData.gearDisplay == "N" -> NeonYellow
                            else -> Color.White
                        },
                        fontSize = if (telemetryData.gearDisplay.length > 2) 36.sp else 52.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Velocímetro Digital Principal
            val speedValue = if (isUseMph) telemetryData.speedMph else telemetryData.speedKmh
            val speedUnit = if (isUseMph) "MPH" else "KM/H"

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Text(
                    text = String.format("%.0f", speedValue),
                    color = Color.White,
                    fontSize = 92.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = (-2).sp,
                    modifier = Modifier.shadow(16.dp, ambientColor = NeonCyan, spotColor = NeonCyan)
                )
                Text(
                    text = speedUnit,
                    color = NeonCyan,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 4.sp
                )
            }
        }
    }
}

@Composable
private fun BadgeIndicator(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(DarkBg)
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun HUDBottomTelemetry(
    telemetryData: TelemetryData
) {
    val rpmPercent = if (telemetryData.maxRpm > 0) {
        (telemetryData.rpm.toFloat() / telemetryData.maxRpm.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val animatedRpmPercent by animateFloatAsState(
        targetValue = rpmPercent,
        animationSpec = tween(durationMillis = 50),
        label = "RPM"
    )

    val rpmColor by animateColorAsState(
        targetValue = when {
            animatedRpmPercent > 0.90f -> NeonRed
            animatedRpmPercent > 0.75f -> NeonYellow
            else -> NeonCyan
        },
        label = "RPM Color"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CardBg)
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        // Cabeçalho Tacômetro
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TACÔMETRO (RPM)",
                color = TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "${telemetryData.rpm} / ${telemetryData.maxRpm}",
                color = rpmColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Barra de Progresso de RPM em Gradiente Neon
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(DarkBg)
                .border(1.dp, rpmColor.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedRpmPercent)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                NeonBlue,
                                NeonCyan,
                                if (animatedRpmPercent > 0.75f) NeonYellow else NeonCyan,
                                if (animatedRpmPercent > 0.90f) NeonRed else NeonCyan
                            )
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Indicadores dos Pedais (Acelerador e Freio)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Barra de Freio (Vermelho)
            PedalIndicator(
                label = "FREIO",
                value = telemetryData.brake,
                color = NeonRed,
                modifier = Modifier.weight(1f)
            )
            // Barra de Acelerador (Verde/Ciano)
            PedalIndicator(
                label = "ACELERADOR",
                value = telemetryData.throttle,
                color = NeonGreen,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PedalIndicator(
    label: String,
    value: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "${(value * 100).toInt()}%",
                color = color,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(DarkBg)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(value.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
    }
}
