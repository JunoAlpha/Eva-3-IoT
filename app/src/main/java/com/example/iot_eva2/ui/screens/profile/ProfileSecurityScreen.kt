package com.example.iot_eva2.ui.screens.profile

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.iot_eva2.ui.screens.profile.dialogs.ChangePasswordDialog
import com.example.iot_eva2.ui.theme.*

@Composable
fun ProfileSecurityScreen(
    viewModel: ProfileViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUser.collectAsState()
    val fullName by viewModel.fullName.collectAsState()
    val email by viewModel.email.collectAsState()
    val phone by viewModel.phone.collectAsState()
    val mfaEnabled by viewModel.mfaEnabled.collectAsState()
    val showChangePasswordDialog by viewModel.showChangePasswordDialog.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearStatusMessage()
        }
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { viewModel.dismissChangePasswordDialog() },
            onPasswordChanged = { current, newPass -> viewModel.onPasswordChanged(current, newPass) }
        )
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceWhite,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = false,
                    onClick = onNavigateToDashboard,
                    icon = {
                        Icon(Icons.Outlined.GridView, contentDescription = "Inicio")
                    },
                    label = { Text("Inicio") },
                    colors = NavigationBarItemDefaults.colors(
                        unselectedIconColor = TextoSecundario,
                        unselectedTextColor = TextoSecundario
                    )
                )

                NavigationBarItem(
                    selected = true,
                    onClick = { /* Pantalla actual */ },
                    icon = {
                        Icon(Icons.Outlined.PersonOutline, contentDescription = "Perfil")
                    },
                    label = { Text("Perfil", fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AzulBotones,
                        selectedTextColor = AzulBotones,
                        indicatorColor = Color(0xFFD6E8F5)
                    )
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(CelesteCabecera)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            // Header with Back Arrow and Help icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = AzulOscuro
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Perfil y seguridad",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = AzulOscuro
                    )
                }

                IconButton(onClick = {
                    Toast.makeText(
                        context,
                        "Sistema Smart Gateway Peaje - Caseta Valdivia Norte v1.0",
                        Toast.LENGTH_LONG
                    ).show()
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = "Ayuda",
                        tint = AzulOscuro
                    )
                }
            }

            // White rounded sheet
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = SurfaceWhite
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp)
                ) {
                    // Avatar Card
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFFF7FAFD),
                        border = ButtonDefaults.outlinedButtonBorder(enabled = true),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val displayName = fullName.ifBlank { currentUser?.fullName ?: "Administrador" }
                            val initials = displayName.split(" ")
                                .filter { it.isNotBlank() }
                                .take(2)
                                .map { it.first().uppercaseChar() }
                                .joinToString("")
                                .ifEmpty { "AD" }

                            Box(modifier = Modifier.size(68.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFCFE5F7)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = initials,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AzulBotones
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(AzulBotones)
                                        .align(Alignment.BottomEnd)
                                        .clickable {
                                            Toast.makeText(
                                                context,
                                                "Foto de perfil actualizada",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Editar avatar",
                                        tint = SurfaceWhite,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Column {
                                Text(
                                    text = displayName,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextoPrincipal
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Administrador • Caseta Valdivia Norte",
                                    fontSize = 12.sp,
                                    color = TextoSecundario
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // Datos personales Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Datos personales",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextoPrincipal
                        )
                        IconButton(
                            onClick = {
                                Toast.makeText(
                                    context,
                                    "Modifica los campos y pulsa 'Guardar Cambios'",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Editar",
                                tint = AzulBotones,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Field: Nombre Completo
                    Text(text = "Nombre completo", fontSize = 12.sp, color = TextoSecundario)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { viewModel.onFullNameChange(it) },
                        placeholder = {
                            Text(text = "Ej. Cristóbal Ruiz González", color = Color(0xFF9EACB7), fontSize = 14.sp)
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.PersonOutline, contentDescription = null, tint = TextoSecundario)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Field: Correo electrónico
                    Text(text = "Correo electrónico", fontSize = 12.sp, color = TextoSecundario)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { viewModel.onEmailChange(it) },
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

                    Spacer(modifier = Modifier.height(12.dp))

                    // Field: Teléfono
                    Text(text = "Teléfono", fontSize = 12.sp, color = TextoSecundario)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { viewModel.onPhoneChange(it) },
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

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = { viewModel.saveChanges() },
                        colors = ButtonDefaults.buttonColors(containerColor = AzulBotones),
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = SurfaceWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Guardar Cambios",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SurfaceWhite
                        )
                    }

                    Spacer(modifier = Modifier.height(30.dp))

                    // Sección: Seguridad de la Cuenta
                    Text(
                        text = "Seguridad de la Cuenta",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextoPrincipal
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Cambiar Contraseña Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceWhite,
                        border = ButtonDefaults.outlinedButtonBorder(enabled = true),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.openChangePasswordDialog() }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = AzulBotones,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Cambiar Contraseña",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextoPrincipal
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Autenticación Multifactor (MFA / TOTP) Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceWhite,
                        border = ButtonDefaults.outlinedButtonBorder(enabled = true),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Fingerprint,
                                        contentDescription = null,
                                        tint = AzulBotones,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Autenticación Multifactor (MFA / TOTP)",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextoPrincipal
                                        )
                                        Text(
                                            text = if (mfaEnabled) "Activada" else "Desactivada",
                                            fontSize = 12.sp,
                                            color = if (mfaEnabled) VerdeExito else TextoSecundario
                                        )
                                    }
                                }

                                Switch(
                                    checked = mfaEnabled,
                                    onCheckedChange = { viewModel.onMfaToggle(it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = SurfaceWhite,
                                        checkedTrackColor = AzulBotones
                                    )
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Protege tu cuenta con códigos temporales de tu aplicación de autenticación.",
                                fontSize = 12.sp,
                                color = TextoSecundario,
                                lineHeight = 16.sp
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            HorizontalDivider(color = Color(0xFFEDF2F6), thickness = 1.dp)

                            Spacer(modifier = Modifier.height(12.dp))

                            // Shield protection note
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = VerdeExito,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Este dispositivo está protegido",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextoPrincipal
                                    )
                                    Text(
                                        text = "Último acceso: hoy, 18:12",
                                        fontSize = 11.sp,
                                        color = TextoSecundario
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // Botón Cerrar sesión
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.logout()
                                onLogout()
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = "Cerrar sesión",
                                tint = RojoPeligro,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Cerrar sesión",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = RojoPeligro
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
