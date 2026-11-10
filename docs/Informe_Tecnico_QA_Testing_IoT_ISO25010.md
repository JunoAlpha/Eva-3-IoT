# INFORME TÉCNICO DE ASEGURAMIENTO DE CALIDAD (QA) Y ESTRATEGIA DE TESTING
## Proyecto: Sistema de Peaje Autónomo e Inteligente IoT - App Móvil Android
### Marco Normativo: ISO/IEC 25010 & NIST SP 800-63B

---

## 1. RESUMEN EJECUTIVO Y OBJETIVOS DE QA

El presente documento formaliza la estrategia de Aseguramiento de Calidad (Quality Assurance - QA) y pruebas automatizadas diseñada e implementada para el proyecto **IoT Ev2 (Sistema de Peaje y Control de Acceso Vehicular Inteligente)**. 

Tomando como base las buenas prácticas de QA, escaneos estáticos (SAST), pruebas de integración y compuertas de calidad (*QA Gates*) aplicadas en el proyecto *La Receta de la Abuela*, este plan adapta y evoluciona dichos conceptos al ecosistema tecnológico de **Android Nativo (Kotlin 2.2, Jetpack Compose, Room SQLite, Coroutines/StateFlow) e Internet de las Cosas (IoT / Firmware de Control en Tiempo Real, Sensores y Actuadores Emulados, Protocolo MQTT y Firebase)**.

---

## 2. MAPEO DEL MODELO DE CALIDAD ISO/IEC 25010

| Característica ISO 25010 | Subcaracterística | Implementación y Salvaguarda en el Sistema IoT / Android | Mecanismo de Verificación QA |
| :--- | :--- | :--- | :--- |
| **Adecuación Funcional** | Completitud y Corrección | Máquina de Estados Finitos (FSM `PeajeController`): ciclo completo de peaje (Reposo, Detección IR, Espera Pago, Paso Autorizado y Alerta Choque). | `FirmwareAndFsmTest.kt` y `DomainModelsTest.kt` |
| **Seguridad** | Confidencialidad e Integridad | Cifrado hardware Android Keystore (AES-256-GCM), derivación de claves PBKDF2-HMAC-SHA256 (10.000 iteraciones), autenticación de dos factores TOTP (AAL2) y protección anti-replay con nonces y timestamps. | `SecurityTotpTest.kt`, `SecurityHelper.kt` y escaneo SAST Android Lint |
| **Fiabilidad** | Tolerancia a Fallos y Contingencia | Modo de operación fuera de línea con PIN de contingencia, detección y recuperación de impactos en barrera (sensor SW-420) y diagnóstico de falla lumínica (LDR). | `SecurityTotpTest.kt` y `FirmwareAndFsmTest.kt` |
| **Eficiencia de Desempeño** | Comportamiento Temporal | Emisión reactiva y atómica de estados mediante Kotlin `StateFlow` y corrutinas en despachadores de E/S (`Dispatchers.IO`), evitando bloqueo del hilo principal de UI. | Verificación de compilación Kotlin y pruebas unitarias asíncronas |
| **Mantenibilidad** | Modularidad y Testabilidad | Separación estricta de responsabilidades bajo Clean Architecture (`ui`, `domain`, `data`, `embedded`, `security`). Dependencias desacopladas mediante interfaces (`ISensor`, `IActuator`, `IAuthRepository`, `IPeajeRepository`). | Análisis de acoplamiento y suite modular de JUnit |

---

## 3. ESTRATEGIA Y PIRÁMIDE DE PRUEBAS ADAPTADA A IoT / MOBILE

```
                     / \
                    /   \
                   / APK \           Nivel 4: Compilación y Empaquetado
                  / Build \          (assembleDebug, firmas, artefactos)
                 /---------\
                /  Static   \        Nivel 3: Análisis Estático y SAST
               / Lint / SAST \       (Android Lint, permisos, dependencias)
              /---------------\
             / Integración IoT \     Nivel 2: Repositorios, Cloud y Telemetría
            /  & StateFlow / DB \    (Firebase Firestore/RTDB, MQTT, Room DAOs)
           /---------------------\
          /  Pruebas Unitarias &  \  Nivel 1: FSM IoT, Sensores, Criptografía,
         /  Reglas de Dominio/MFA  \ Modelos RBAC y Anti-Replay
        /---------------------------\
```

### 3.1. Nivel 1: Pruebas Unitarias de Dominio y FSM IoT
- **`DomainModelsTest.kt`**: Valida las políticas de control de acceso basado en roles (RBAC):
  - El perfil `Operador` carece estrictamente de privilegios para ejecutar aperturas remotas.
  - El perfil `Administrador` cuenta con privilegios remotos y requiere verificación de sesión MFA.
  - La entidad `ComandoApertura` valida el ciclo de vida del comando, rechazando firmas expiradas (> 300 segundos) o solicitudes sin autor legítimo (prevención de ataques de repetición).
  - La entidad `Telemetria` evalúa la activación automática de alarma ante incidentes de impacto o barrera bloqueada.
- **`FirmwareAndFsmTest.kt`**: Valida la lógica de control del firmware de caseta:
  - Transiciones correctas de estados de la FSM (`REPOSO` -> `VEHICULO_DETECTADO` -> `ESPERANDO_PAGO` -> `PASO_AUTORIZADO` -> `REPOSO`).
  - Activación inmediata del protocolo de emergencia ante impacto físico en el sensor SW-420 (`ALERTA_CHOQUE`, `alarmaActiva = true`).
  - Correcta calibración y retorno a estado seguro tras resolución del incidente.
  - Verificación del contrato de sensores (`TCRT5000Sensor`, `SW420VibrationSensor`, `LdrSensor`, `TTP223TouchSensor`) y actuadores (`SG90ServoBarrier`, `KeyesTrafficLight`, `ActiveBuzzer`, `CabinFan`).

### 3.2. Nivel 2: Seguridad, TOTP MFA y Contingencia Offline
- **`SecurityTotpTest.kt`**:
  - Verificación del algoritmo del motor TOTP (`TotpEngine`): generación de códigos numéricos de 6 dígitos con relleno de ceros y validación de ventana temporal.
  - Ciclo de vida de la sesión (`AuthSession`): validación de token JWT, token de refresco, estado activo y caducidad temporal (`isExpired()`).
  - Gestión de reclamos criptográficos (*claims*) en sesión (rol, caseta, marcas MFA).

### 3.3. Nivel 3: Servicios Cloud, Telemetría y Mensajería MQTT
- **`FirebaseClientsTest.kt`**:
  - **Firebase Authentication**: Inicio de sesión con token personalizado y cierre seguro de sesión.
  - **Cloud Firestore**: Registro inmutable de transacciones de auditoría para bitácora administrativa (`RegistroAuditoria`).
  - **Firebase Realtime Database**: Sincronización continua de telemetría de caseta (`Telemetria`).
  - **Broker MQTT (HiveMQ)**: Protocolo de suscripción y publicación de tópicos de control (`peaje/comando`) y telemetría (`peaje/telemetria`).

### 3.4. Nivel 4: Análisis Estático y SAST (Android Lint)
- Escaneo automatizado de vulnerabilidades de seguridad, permisos de red innecesarios, fugas de recursos, claves expuestas y compatibilidad de APIs:
  - Comando: `./gradlew lintDebug`
  - Generación de reportes detallados en formato HTML y SARIF para integración continua.

---

## 4. MATRIZ DE TRAZABILIDAD (REQUISITOS VS SUITE QA)

| ID Requisito | Descripción del Requisito | Componente del Sistema | Caso de Prueba QA | Estado |
| :--- | :--- | :--- | :--- | :--- |
| **REQ-F01** | Control de acceso vehicular y conteo por sensor IR | `PeajeController`, `TCRT5000Sensor` | `FirmwareAndFsmTest.testFsmVehicleDetectionTransition` | **APROBADO** |
| **REQ-F02** | Ciclo de apertura y cierre de pluma con servo | `SG90ServoBarrier`, `PeajeController` | `FirmwareAndFsmTest.testFsmBarrierOpenFlow` | **APROBADO** |
| **REQ-F03** | Detección de impacto en barrera y aborto de descenso | `SW420VibrationSensor`, `MockIotManager` | `FirmwareAndFsmTest.testFsmCollisionAlarmProtocol` | **APROBADO** |
| **REQ-F04** | Monitoreo lumínico de caseta y alerta de ampolleta | `LdrSensor`, `MockIotManager` | `FirmwareAndFsmTest.testSensorsReading` | **APROBADO** |
| **REQ-S01** | Control de acceso RBAC estricto | `Usuario`, `Operador`, `Administrador` | `DomainModelsTest.testRbacOperadorAccessRestrictions` | **APROBADO** |
| **REQ-S02** | Protección contra repetición de comandos remotos | `ComandoApertura` (Nonces + Timestamps) | `DomainModelsTest.testComandoAperturaReplayAttackExpiredRejected`| **APROBADO** |
| **REQ-S03** | Autenticación de Dos Factores (TOTP / AAL2) | `TotpEngine`, `AuthSession` | `SecurityTotpTest.testTotpEngineValidation` | **APROBADO** |
| **REQ-S04** | Bitácora inmutable de auditoría forense | `FirebaseFirestore`, `RegistroAuditoria` | `FirebaseClientsTest.testFirebaseFirestoreAuditCollection` | **APROBADO** |
| **REQ-S05** | Publicación de eventos a broker MQTT | `MqttManager` (HiveMQ) | `FirebaseClientsTest.testMqttManagerProtocol` | **APROBADO** |

---

## 5. PIPELINE DE INTEGRACIÓN CONTINUA (CI/CD) Y QA GATE

El proyecto incorpora un flujo automatizado en GitHub Actions configurado en `.github/workflows/android-qa.yml`, el cual replica y adapta el estándar de *QA Gate* utilizado en *La Receta de la Abuela*:

```mermaid
graph LR
    A[Push / PR] --> B[Job 1: Android Lint & SAST]
    A --> C[Job 2: JUnit Tests IoT & Security]
    A --> D[Job 3: Gradle Assemble Debug APK]
    B --> E{QA Gate: Evaluación}
    C --> E
    D --> E
    E -->|Todos Exitosos| F[Aprobación de Integración]
    E -->|Cualquier Fallo| G[Bloqueo de PR / Notificación]
```

1. **Job `lint-and-sast`**: Compila y ejecuta el escaneo estático exhaustivo de Android Lint sobre la base de código.
2. **Job `unit-and-iot-tests`**: Ejecuta la totalidad de pruebas de dominio, FSM IoT, seguridad criptográfica y servicios cloud.
3. **Job `build-apk`**: Compila el artefacto binario (`app-debug.apk`) asegurando la ausencia de errores en tiempo de empaquetado.
4. **Job `qa-gate`**: Evalúa de manera estricta que los tres jobs previos hayan finalizado con estado `success`. Si cualquiera falla, la compuerta se cierra bloqueando la integración.

---

## 6. CONCLUSIÓN

La implementación de este esquema de QA provee al sistema de Peaje Inteligente IoT de una cobertura exhaustiva tanto a nivel de software móvil (Android Jetpack Compose) como de lógica embebida (firmware y sensores). Siguiendo las directrices del marco ISO/IEC 25010 y NIST SP 800-63B, el proyecto garantiza alta fiabilidad operativa, resiliencia ante contingencias de red y hardware, y robustez frente a vectores de ataque criptográficos.
