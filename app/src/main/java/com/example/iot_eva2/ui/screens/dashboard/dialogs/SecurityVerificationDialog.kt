package com.example.iot_eva2.ui.screens.dashboard.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.iot_eva2.ui.theme.AzulBotones
import com.example.iot_eva2.ui.theme.SurfaceWhite
import com.example.iot_eva2.ui.theme.TextoPrincipal
import com.example.iot_eva2.ui.theme.TextoSecundario
import kotlinx.coroutines.delay

@Composable
fun SecurityVerificationDialog(
    onDismiss: () -> Unit,
    onVerifySuccess: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    var secondsLeft by remember { mutableIntStateOf(42) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(250L)
        focusRequester.requestFocus()
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
        }
    }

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
                // Top close and icon row
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE3F2FD))
                            .align(Alignment.CenterStart),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = "Shield",
                            tint = AzulBotones,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Cerrar",
                            tint = Color.Gray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Verificación de Seguridad",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextoPrincipal,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Start
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Ingresa el código temporal de 6 dígitos de tu app autenticadora",
                    fontSize = 14.sp,
                    color = TextoSecundario,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Start
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Invisible BasicTextField overlay to capture keyboard typing
                BasicTextField(
                    value = code,
                    onValueChange = { input ->
                        if (input.length <= 6 && input.all { it.isDigit() }) {
                            code = input
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .focusRequester(focusRequester)
                        .size(1.dp)
                )

                // 6 digits row (Interactive, clicking requests keyboard focus)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { focusRequester.requestFocus() },
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (index in 0 until 6) {
                        val digitChar = code.getOrNull(index)?.toString() ?: ""
                        val isCurrent = index == code.length || (index == 5 && code.length == 6)
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isCurrent) 2.dp else 1.dp,
                                    color = if (isCurrent) AzulBotones else Color(0xFFD6E2EA),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .background(SurfaceWhite),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = digitChar.ifEmpty { "•" },
                                fontSize = if (digitChar.isNotEmpty()) 20.sp else 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (digitChar.isNotEmpty()) TextoPrincipal else Color(0xFFB0BEC5)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Expiry timer
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = "Reloj",
                        tint = AzulBotones,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Expira en 00:${secondsLeft.toString().padStart(2, '0')}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = AzulBotones
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Verify Button (Cualquier número es aceptado en modo prototipo)
                Button(
                    onClick = onVerifySuccess,
                    colors = ButtonDefaults.buttonColors(containerColor = AzulBotones),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "Verificar e Ingresar",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SurfaceWhite
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Volver al inicio de sesión",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = AzulBotones
                    )
                }
            }
        }
    }
}
