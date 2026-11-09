package com.example.iot_eva2.ui.screens.dashboard.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.iot_eva2.ui.theme.*

data class NotificationItem(
    val id: Int,
    val title: String,
    val description: String,
    val timestamp: String,
    val icon: ImageVector,
    val iconTint: Color,
    val iconBg: Color
)

@Composable
fun NotificationsDialog(
    onDismiss: () -> Unit
) {
    val sampleNotifications = listOf(
        NotificationItem(
            id = 1,
            title = "Peaje pagado en caseta",
            description = "Paso Peaje #403 cobrado en efectivo ($1.500 CLP)",
            timestamp = "19:30 / 09-11-2026",
            icon = Icons.Outlined.Paid,
            iconTint = AzulBotones,
            iconBg = Color(0xFFE8F1F8)
        ),
        NotificationItem(
            id = 2,
            title = "Apertura de barrera autorizada",
            description = "Paso habilitado por operador en caseta",
            timestamp = "18:31 / 09-11-2026",
            icon = Icons.Outlined.CheckCircle,
            iconTint = VerdeExito,
            iconBg = VerdeExitoBg
        ),
        NotificationItem(
            id = 3,
            title = "Peaje pagado en caseta",
            description = "Paso Peaje #402 cobrado en efectivo ($1.500 CLP)",
            timestamp = "16:04 / 09-11-2026",
            icon = Icons.Outlined.Paid,
            iconTint = AzulBotones,
            iconBg = Color(0xFFE8F1F8)
        ),
        NotificationItem(
            id = 4,
            title = "Alerta de iluminación de caseta",
            description = "Sensor LDR: Iluminación encendida y operativa",
            timestamp = "14:20 / 09-11-2026",
            icon = Icons.Outlined.Lightbulb,
            iconTint = NaranjaAlertaText,
            iconBg = NaranjaAlertaBg
        ),
        NotificationItem(
            id = 5,
            title = "Apertura de turno administrativo",
            description = "Sesión iniciada correctamente en Caseta Valdivia Norte",
            timestamp = "08:00 / 09-11-2026",
            icon = Icons.Outlined.Shield,
            iconTint = AzulBotones,
            iconBg = Color(0xFFE8F1F8)
        )
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SurfaceWhite,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                // Header with bell icon, title and close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFE8F1F8)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Notificaciones",
                                tint = AzulBotones,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Notificaciones",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextoPrincipal
                            )
                            Text(
                                text = "Caseta Valdivia Norte",
                                fontSize = 12.sp,
                                color = TextoSecundario
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Cerrar",
                            tint = Color.Gray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = BordeSuave, thickness = 1.dp)
                Spacer(modifier = Modifier.height(10.dp))

                // List of notifications
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sampleNotifications) { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFF7FAFD),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(item.iconBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint = item.iconTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextoPrincipal
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.description,
                                        fontSize = 12.sp,
                                        color = TextoSecundario,
                                        lineHeight = 16.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = item.timestamp,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = AzulBotones
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = AzulBotones),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text(
                        text = "Cerrar Notificaciones",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SurfaceWhite
                    )
                }
            }
        }
    }
}
