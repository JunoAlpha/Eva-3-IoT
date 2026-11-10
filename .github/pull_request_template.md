## ?? Descripción del Cambio
<!-- Resume brevemente qué problema resuelve o qué funcionalidad agrega este PR -->

## ??? Tecnologías y Módulos Afectados
- [ ] Aplicación Android (Jetpack Compose / Navigation / ViewModels)
- [ ] Módulo IoT / Firmware Emulado (FSM PeajeController, Sensores TCRT5000/SW420/LDR, Actuadores)
- [ ] Capa de Datos / Persistencia Local (Room SQLite DAOs: User, Payment, Alert)
- [ ] Capa de Seguridad (NIST SP 800-63B, Android Keystore, AES-256-GCM, TOTP Engine)
- [ ] Integración Cloud (Firebase Firestore, Realtime DB, Broker MQTT HiveMQ)

## ?? Pruebas Realizadas y QA Checklist
- [ ] **Android Lint:** Análisis estático sin errores bloqueantes (`./gradlew lintDebug`).
- [ ] **Pruebas Unitarias:** Todas las suites pasan con éxito (`./gradlew testDebugUnitTest`).
- [ ] **Simulación FSM IoT:** Verificado el ciclo de estados (Reposo -> Detección -> Pago -> Apertura -> Cierre).
- [ ] **Protocolo de Seguridad / Alarma:** Verificada la activación de alarma ante impacto SW-420.
- [ ] **Generación de Binario:** APK Debug compila limpiamente (`./gradlew assembleDebug`).

## ?? Evidencia / Screenshots (Opcional)
<!-- Adjunta capturas del dashboard, diálogo de diagnóstico o resultado de tests si aplica -->

## ?? Consideraciones de Seguridad
<!-- Indica si este cambio toca endpoints, tokens, cifrado Keystore o hashing PBKDF2 -->
