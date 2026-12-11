package com.example.iot_eva2.ui.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.iot_eva2.data.local.entity.PaymentEntity
import com.example.iot_eva2.ui.screens.dashboard.dialogs.BarrierEmergencyDialog
import com.example.iot_eva2.ui.screens.dashboard.dialogs.LdrDiagnosticDialog
import com.example.iot_eva2.ui.screens.dashboard.dialogs.NotificationsDialog
import com.example.iot_eva2.ui.screens.dashboard.dialogs.PaymentReceiptDialog
import com.example.iot_eva2.ui.theme.*
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onNavigateToProfile: () -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val systemState by viewModel.systemState.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val paymentsList by viewModel.paymentsList.collectAsState()
    val periodTotalAmount by viewModel.periodTotalAmount.collectAsState()
    val showLdrDialog by viewModel.showLdrDialog.collectAsState()
    val showBarrierEmergencyDialog by viewModel.showBarrierEmergencyDialog.collectAsState()
    val showNotificationsDialog by viewModel.showNotificationsDialog.collectAsState()
    val selectedPaymentReceipt by viewModel.selectedPaymentForReceipt.collectAsState()
    val successMessage by viewModel.successMessage.collectAsState()
    val showIpDialog by viewModel.showIpDialog.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    val userName = currentUser?.fullName?.split(" ")?.firstOrNull() ?: "Cristóbal"
    val isBarrierOpen = systemState.barrierAngle > 45 || systemState.semaphore == "GREEN"

    // Notificación Snackbar para cada acción exitosa del operador / admin
    LaunchedEffect(successMessage) {
        successMessage?.let {
            snackbarHostState.showSnackbar(
                message = it,
                duration = SnackbarDuration.Short
            )
            viewModel.clearSuccessMessage()
        }
    }

    // Diálogos modales (LDR, Impacto SW-420, Comprobante de Pago)
    if (showLdrDialog) {
        LdrDiagnosticDialog(
            lightOn = systemState.lightsOn,
            ldrPercent = systemState.ldrPercent,
            onForceRestart = { viewModel.forceRestartLights() },
            onMarkResolved = { viewModel.resolveLdrIncident() },
            onDismiss = { viewModel.dismissLdrDialog() }
        )
    }

    if (showBarrierEmergencyDialog) {
        BarrierEmergencyDialog(
            onUnlockAndCalibrate = { viewModel.calibrateAndUnlockBarrier() },
            onDismiss = { viewModel.dismissBarrierEmergencyDialog() }
        )
    }

    if (selectedPaymentReceipt != null) {
        PaymentReceiptDialog(
            payment = selectedPaymentReceipt,
            onDismiss = { viewModel.dismissReceipt() }
        )
    }

    if (showNotificationsDialog) {
        NotificationsDialog(
            onDismiss = { viewModel.dismissNotifications() }
        )
    }

    if (showIpDialog) {
        var ipText by remember { mutableStateOf(systemState.arduinoIp) }
        AlertDialog(
            onDismissRequest = { viewModel.dismissIpDialog() },
            title = { Text("IP del Arduino", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Ingresa la IP que muestra el Monitor Serie del Arduino (\"IP del Arduino: ...\"). El teléfono debe estar en la misma red Wi-Fi o ser el hotspot.",
                        fontSize = 12.sp,
                        color = TextoSecundario
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = ipText,
                        onValueChange = { ipText = it },
                        singleLine = true,
                        label = { Text("Ej: 192.168.43.100") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.saveArduinoIp(ipText) },
                    enabled = ipText.isNotBlank()
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissIpDialog() }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    containerColor = AzulOscuro,
                    contentColor = SurfaceWhite,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(VerdeExito)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = data.visuals.message,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = SurfaceWhite
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceWhite,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = true,
                    onClick = { /* Pantalla actual */ },
                    icon = {
                        Icon(Icons.Outlined.GridView, contentDescription = "Inicio")
                    },
                    label = { Text("Inicio", fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AzulBotones,
                        selectedTextColor = AzulBotones,
                        indicatorColor = Color(0xFFD6E8F5)
                    )
                )

                NavigationBarItem(
                    selected = false,
                    onClick = onNavigateToProfile,
                    icon = {
                        Icon(Icons.Outlined.PersonOutline, contentDescription = "Perfil")
                    },
                    label = { Text("Perfil") },
                    colors = NavigationBarItemDefaults.colors(
                        unselectedIconColor = TextoSecundario,
                        unselectedTextColor = TextoSecundario
                    )
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(FondoOffWhite)
                .padding(innerPadding)
        ) {
            // Cabecera: Celeste Cabecera (#75B9E7) - Fiel a Figma Imagen 5
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CelesteCabecera)
                        .padding(horizontal = 20.dp, vertical = 22.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Smart Gateway Peaje",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF1E3A52)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Hola, $userName",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = AzulOscuro
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Caseta Valdivia Norte",
                                fontSize = 13.sp,
                                color = Color(0xFF1E3A52)
                            )
                        }

                        // Campana de notificaciones funcional con badge
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(SurfaceWhite)
                                .clickable { viewModel.openNotifications() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Notificaciones",
                                tint = AzulOscuro,
                                modifier = Modifier.size(24.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(RojoPeligro)
                                    .align(Alignment.TopEnd)
                            )
                        }
                    }
                }
            }

            // Tarjeta Superior Oscura: Estado Vía y Total Pagado Mes (#1E3240)
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = AzulOscuro,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Estado Vía
                        Column(modifier = Modifier.weight(1.1f)) {
                            Text(
                                text = "Estado Vía:",
                                fontSize = 12.sp,
                                color = TextoMuted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val dotColor = when {
                                    systemState.hasBarrierImpact -> RojoPeligro
                                    isBarrierOpen -> VerdeExito
                                    systemState.semaphore.startsWith("YELLOW") -> Color(0xFFFFC107)
                                    else -> RojoPeligro
                                }
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        systemState.hasBarrierImpact -> "Descenso abortado"
                                        isBarrierOpen -> "Semáforo Verde"
                                        systemState.semaphore.startsWith("YELLOW") -> "Semáforo Amarillo"
                                        else -> "Semáforo Rojo"
                                    },
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SurfaceWhite
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when {
                                    systemState.hasBarrierImpact -> "Servo revertido • Alarma activa"
                                    else -> systemState.statusText
                                },
                                fontSize = 11.sp,
                                color = TextoMuted
                            )
                        }

                        // Divisor vertical
                        Box(
                            modifier = Modifier
                                .height(46.dp)
                                .width(1.dp)
                                .background(Color(0xFF2C4456))
                        )

                        Spacer(modifier = Modifier.width(16.dp))

                        // Total Pagado / Recaudado según filtro
                        Column(modifier = Modifier.weight(0.9f)) {
                            Text(
                                text = when (selectedFilter) {
                                    "DIARIO" -> "Total Hoy:"
                                    "SEMANAL" -> "Total Semana:"
                                    else -> "Total Pagado Mes:"
                                },
                                fontSize = 12.sp,
                                color = TextoMuted
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$${String.format(Locale.US, "%,.0f", periodTotalAmount).replace(',', '.')}",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = SurfaceWhite
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when (selectedFilter) {
                                    "DIARIO" -> "CLP • Recaudación diaria"
                                    "SEMANAL" -> "CLP • Acumulado semanal"
                                    else -> "CLP • Acumulado mensual"
                                },
                                fontSize = 11.sp,
                                color = TextoMuted
                            )
                        }
                    }
                }
            }

            // Tarjeta Central Azul IoT: Control Administrativo y Apertura de Emergencia (#0F6899)
            // Fiel a Figma Imagen 5 y 6
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = AzulBotones,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Estado de conexión con el Arduino (toca para configurar la IP)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x33FFFFFF))
                                .clickable { viewModel.openIpDialog() }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (systemState.connected) VerdeExito else RojoPeligro)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (systemState.connected) "Arduino conectado • ${systemState.arduinoIp}"
                                else "Sin conexión • ${systemState.arduinoIp} (tocar para cambiar)",
                                fontSize = 11.sp,
                                color = SurfaceWhite
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Icono de vehículo: se ilumina cuando la barrera IR detecta un auto
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(if (systemState.irDetected) Color(0xFFFFF3C4) else Color(0xFFE3F2FD)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DirectionsCar,
                                contentDescription = "Vehículo",
                                tint = AzulBotones,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = when {
                                !systemState.connected -> "Sensor IR sin datos"
                                systemState.irDetected -> "Vehículo Detectado"
                                else -> "Sin Vehículo en Vía"
                            },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = SurfaceWhite
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Lecturas en vivo de los sensores
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            SensorReading("Barrera IR", when {
                                systemState.irFault -> "Revisar"
                                systemState.irDetected -> "Cortada"
                                else -> "Libre"
                            })
                            SensorReading("LDR", "${systemState.ldrPercent}%")
                            SensorReading("Pluma", "${systemState.barrierAngle}°")
                            SensorReading("Pasadas", "${systemState.vehicleCount}")
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Botón central: Apertura de barrera por emergencia (Figma Imagen 5 y 6)
                        if (isBarrierOpen) {
                            Button(
                                onClick = { viewModel.closeBarrier() },
                                colors = ButtonDefaults.buttonColors(containerColor = VerdeBarreraAbierta),
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Text(
                                    text = "Barrera abierta • Tocar para cerrar",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SurfaceWhite
                                )
                            }
                        } else {
                            Button(
                                onClick = { viewModel.openEmergencyBarrier() },
                                colors = ButtonDefaults.buttonColors(containerColor = SurfaceWhite),
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CreditCard,
                                    contentDescription = null,
                                    tint = AzulBotones,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Apertura de barrera por emergencia",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AzulBotones
                                )
                            }
                        }
                    }
                }
            }

            // Banner de Alerta LDR (Luz apagada o quemada) - Fiel a Figma Imagen 5
            if (systemState.hasLdrAlert) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = NaranjaAlertaBg,
                        border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                            brush = androidx.compose.ui.graphics.SolidColor(NaranjaAlertaBorder)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = "Alerta LDR",
                                tint = NaranjaAlertaText,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Alerta LDR: Luz de caseta apagada o quemada",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NaranjaAlertaText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Incidente pendiente de revisión",
                                    fontSize = 12.sp,
                                    color = Color(0xFFB55331)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { viewModel.openLdrDialog() },
                                    shape = RoundedCornerShape(16.dp),
                                    border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                                        brush = androidx.compose.ui.graphics.SolidColor(NaranjaAlertaText)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text(
                                        text = "Revisar",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NaranjaAlertaText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Banner de Alerta Crítica SW-420 (Impacto u obstrucción)
            if (systemState.hasBarrierImpact) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = RojoPeligroBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = "Impacto",
                                tint = RojoPeligro,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "¡Alerta Crítica! Obstrucción o Impacto en Barrera",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RojoPeligroDark
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Despeja y revisa la vía antes de calibrar la barrera",
                                    fontSize = 12.sp,
                                    color = RojoPeligro
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = { viewModel.openBarrierEmergencyDialog() },
                                    colors = ButtonDefaults.buttonColors(containerColor = RojoPeligro),
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text(
                                        text = "Desbloquear y Calibrar",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SurfaceWhite
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sección: Historial de Pagos - Fiel a Figma Imagen 5 y 6
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Historial de Pagos",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextoPrincipal
                        )

                        IconButton(onClick = {
                            val nextFilter = when (selectedFilter) {
                                "DIARIO" -> "SEMANAL"
                                "SEMANAL" -> "MENSUAL"
                                else -> "DIARIO"
                            }
                            viewModel.setFilter(nextFilter)
                        }) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Filtro",
                                tint = TextoSecundario
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Filtros: Diario, Semanal, Mensual
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFEBF1F5))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("DIARIO" to "Diario", "SEMANAL" to "Semanal", "MENSUAL" to "Mensual").forEach { (key, label) ->
                            val isSelected = selectedFilter == key
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) AzulBotones else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { viewModel.setFilter(key) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = SurfaceWhite,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = label,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) SurfaceWhite else TextoSecundario
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = when (selectedFilter) {
                            "DIARIO" -> "${paymentsList.size} pasos registrados hoy • $${String.format(Locale.US, "%,.0f", periodTotalAmount).replace(',', '.')} recaudados"
                            "SEMANAL" -> "${paymentsList.size} pasos esta semana • $${String.format(Locale.US, "%,.0f", periodTotalAmount).replace(',', '.')} recaudados"
                            else -> "${paymentsList.size} pasos en el mes • $${String.format(Locale.US, "%,.0f", periodTotalAmount).replace(',', '.')} acumulados"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextoSecundario,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // Lista de pagos desde Room (Top items #403, #402, #401)
            items(paymentsList) { payment ->
                PaymentItemRow(
                    payment = payment,
                    onClick = { viewModel.showReceipt(payment) }
                )
            }

            // Elemento de alerta en el historial (Sensor SW-420 como en Figma)
            item {
                Surface(
                    color = SurfaceWhite,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable { viewModel.openBarrierEmergencyDialog() },
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFE8F1F8)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = RojoPeligro,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Alerta Interrupción Barra",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextoPrincipal
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "11:10 • Impacto en barrera",
                                fontSize = 12.sp,
                                color = TextoSecundario
                            )
                        }
                    }
                }
            }

            // Enlace: "Ver todos los movimientos →"
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setFilter("MENSUAL") }
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Ver todos los movimientos →",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AzulBotones
                    )
                }
            }

            // Panel de Configuración y Pruebas Administrativas
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceWhite,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Configuración y Pruebas Administrativas",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextoPrincipal
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Controles administrativos para calibración de barrera y pruebas de sensores de caseta.",
                            fontSize = 11.sp,
                            color = TextoSecundario
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.toggleLights() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (systemState.lightsOn) "Apagar Luz Caseta" else "Encender Luz Caseta",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            OutlinedButton(
                                onClick = { viewModel.triggerSimulatedImpact() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Probar Alarma Impacto",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = RojoPeligro
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = { viewModel.openIpDialog() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Configurar IP Arduino (${systemState.arduinoIp})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
fun PaymentItemRow(
    payment: PaymentEntity,
    onClick: () -> Unit
) {
    Surface(
        color = SurfaceWhite,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFE8F1F8)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Paid,
                    contentDescription = null,
                    tint = AzulBotones,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Paso Peaje #${payment.id}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextoPrincipal
                )
                Spacer(modifier = Modifier.height(2.dp))
                val timeClean = payment.timestamp.substringBefore(" -")
                Text(
                    text = "$timeClean • Pago Efectivo",
                    fontSize = 12.sp,
                    color = TextoSecundario
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$${String.format(Locale.US, "%,.0f", payment.amount).replace(',', '.')}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextoPrincipal
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = payment.status,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = VerdeExito
                )
            }
        }
    }
}

@Composable
private fun SensorReading(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = SurfaceWhite
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = Color(0xFFCFE3F2)
        )
    }
}
