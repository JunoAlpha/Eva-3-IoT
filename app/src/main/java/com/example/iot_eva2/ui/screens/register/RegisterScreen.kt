package com.example.iot_eva2.ui.screens.register

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.iot_eva2.data.repository.TollRepository
import com.example.iot_eva2.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun RegisterScreen(
    onNavigateBack: () -> Unit,
    onRegisterSuccess: () -> Unit
) {
    val context = LocalContext.current
    val repository = remember { TollRepository.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()

    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }

    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val isStrongPassword = password.length >= 8

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CelesteCabecera)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // Header with Back Arrow
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = AzulOscuro
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Registro de Usuario",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = AzulOscuro
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = SurfaceWhite
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp)
                ) {
                    Text(
                        text = "Crea tu cuenta",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = AzulOscuro
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Completa tus datos para acceder a Smart Gateway Peaje.",
                        fontSize = 14.sp,
                        color = TextoSecundario
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Nombre Completo
                    Text(
                        text = "Nombre completo",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextoSecundario
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        placeholder = {
                            Text(text = "Ej. Camila Rojas Soto", color = Color(0xFF9EACB7), fontSize = 14.sp)
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.PersonOutline, contentDescription = null, tint = TextoSecundario)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Correo electrónico
                    Text(
                        text = "Correo electrónico",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextoSecundario
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        placeholder = {
                            Text(text = "ejemplo@peaje.cl", color = Color(0xFF9EACB7), fontSize = 14.sp)
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.Email, contentDescription = null, tint = TextoSecundario)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Teléfono
                    Text(
                        text = "Teléfono",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextoSecundario
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        placeholder = {
                            Text(text = "+56 9 1234 5678", color = Color(0xFF9EACB7), fontSize = 14.sp)
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.Phone, contentDescription = null, tint = TextoSecundario)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Contraseña
                    Text(
                        text = "Contraseña (mínimo 8 caracteres)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextoSecundario
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        placeholder = {
                            Text(text = "Mínimo 8 caracteres", color = Color(0xFF9EACB7), fontSize = 14.sp)
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = TextoSecundario)
                        },
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(
                                    if (isPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = null,
                                    tint = TextoSecundario
                                )
                            }
                        },
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // 4 barras de fuerza
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(4) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (isStrongPassword) VerdeExito else Color(0xFFD6E2EA))
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = if (isStrongPassword) "Contraseña fuerte" else "Contraseña débil",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isStrongPassword) VerdeExito else RojoPeligro
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = errorMessage ?: "",
                            fontSize = 12.sp,
                            color = RojoPeligro
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Botón Crear Cuenta (Fiel a Figma Imagen 3)
                    Button(
                        onClick = {
                            if (fullName.isBlank() || email.isBlank() || password.length < 8) {
                                errorMessage = "Verifica los datos (contraseña mínimo 8 caracteres)"
                                return@Button
                            }
                            coroutineScope.launch {
                                isSubmitting = true
                                val result = repository.registerUser(
                                    fullName = fullName,
                                    email = email,
                                    phone = phone,
                                    password = password,
                                    role = "ADMIN"
                                )
                                isSubmitting = false
                                if (result.isSuccess) {
                                    Toast.makeText(context, "Cuenta creada exitosamente", Toast.LENGTH_SHORT).show()
                                    onRegisterSuccess()
                                } else {
                                    errorMessage = result.exceptionOrNull()?.message ?: "Error al registrar"
                                }
                            }
                        },
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = AzulBotones),
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(color = SurfaceWhite, modifier = Modifier.size(24.dp))
                        } else {
                            Text(
                                text = "Crear Cuenta",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SurfaceWhite
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Box(modifier = Modifier.fillMaxWidth()) {
                        TextButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Text(
                                text = "¿Ya tienes cuenta? Inicia sesión",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AzulBotones
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
