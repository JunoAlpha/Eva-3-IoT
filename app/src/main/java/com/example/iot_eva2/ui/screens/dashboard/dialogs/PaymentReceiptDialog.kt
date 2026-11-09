package com.example.iot_eva2.ui.screens.dashboard.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.iot_eva2.data.local.entity.PaymentEntity
import com.example.iot_eva2.ui.theme.*
import java.util.Locale

@Composable
fun PaymentReceiptDialog(
    payment: PaymentEntity?,
    onDismiss: () -> Unit
) {
    if (payment == null) return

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
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Row: Receipt Icon and "Completado" badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFE8F1F8)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                            contentDescription = "Comprobante",
                            tint = AzulBotones,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(VerdeExitoBg)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = VerdeExito,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Completado",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = VerdeExito
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Comprobante de Pago",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextoPrincipal,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Start
                )

                Text(
                    text = "Paso Peaje #${payment.id}",
                    fontSize = 14.sp,
                    color = TextoSecundario,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Start
                )

                Spacer(modifier = Modifier.height(16.dp))

                HorizontalDivider(color = BordeSuave, thickness = 1.dp)

                Spacer(modifier = Modifier.height(16.dp))

                // Detail table
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Fecha / Hora", fontSize = 13.sp, color = TextoSecundario)
                    Text(
                        text = payment.timestamp,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextoPrincipal
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Caseta", fontSize = 13.sp, color = TextoSecundario)
                    Text(
                        text = "Caseta Valdivia Norte",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextoPrincipal
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Método", fontSize = 13.sp, color = TextoSecundario)
                    Text(
                        text = payment.method,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextoPrincipal
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Código TX", fontSize = 13.sp, color = TextoSecundario)
                    Text(
                        text = payment.txCode,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = AzulBotones
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Amount highlighted Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFEBF3F8))
                        .padding(vertical = 16.dp, horizontal = 20.dp)
                ) {
                    Column {
                        Text(
                            text = "Monto pagado",
                            fontSize = 12.sp,
                            color = TextoSecundario
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$${String.format(Locale.US, "%,.0f", payment.amount).replace(',', '.')} CLP",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = AzulBotones
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = AzulBotones),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "Cerrar Comprobante",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SurfaceWhite
                    )
                }
            }
        }
    }
}
