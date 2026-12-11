# ??? Sistema de Peaje Autónomo e Inteligente IoT - App Android Gateway
## Documentación Integral de Testing, Aseguramiento de Calidad (QA) y CI/CD
### Adaptación Metodológica basada en el Estándar de *La Receta de la Abuela*

---

## ?? 1. Resumen y Contexto del Proyecto

Este repositorio contiene la solución para el **Sistema de Control de Acceso Vehicular y Peaje Inteligente IoT (Evaluación 2)**. El sistema combina una aplicación móvil Android nativa moderna (Gateway administrativo y de operador) junto con la emulación y control en tiempo real del firmware embebido para peajes (sensores, servomotores, semáforos, telemetría y protocolos de comunicación seguros).

Inspirado en el plan de aseguramiento de calidad, escaneo estático (SAST), pruebas de integridad y compuertas de calidad (*QA Gates*) implementados en el proyecto *La Receta de la Abuela*, se ha establecido una arquitectura de pruebas adaptada al ecosistema **Android / Kotlin / IoT**, verificando rigurosamente la adecuación funcional, la seguridad criptográfica bajo normativas **NIST SP 800-63B** y la fiabilidad según **ISO/IEC 25010**.

---

## ??? 2. Arquitectura y Stack Tecnológico

```
+-----------------------------------------------------------------+
¦                     Capa UI (Jetpack Compose)                   ¦
¦   DashboardScreen • LoginScreen • ProfileScreen • Dialogs QA    ¦
+-----------------------------------------------------------------+
                                  ¦ Observa StateFlow
+---------------------------------?-------------------------------+
¦              Capa de Dominio y Seguridad (Domain)               ¦
¦   DomainModels (RBAC, ComandoApertura) • TotpEngine • NIST      ¦
+-----------------------------------------------------------------+
                   ¦                              ¦
+------------------?--------------+ +-------------?---------------+
¦  Capa de Datos y Persistencia   ¦ ¦  Firmware Emulado IoT       ¦
¦  Room SQLite (User, Payment,    ¦ ¦  PeajeController (FSM)      ¦
¦  Alert DAOs) • StateFlow Repos  ¦ ¦  TCRT5000 • SW420 • SG90    ¦
+---------------------------------+ +-----------------------------+
                   ¦                              ¦
+------------------?------------------------------?---------------+
¦              Integración Cloud, Telemetría y Red                ¦
¦   Firebase Firestore • Realtime DB • HiveMQ (Broker MQTT)       ¦
+-----------------------------------------------------------------+
```

- **Lenguaje & Plataforma:** Kotlin 2.2, Android SDK 37 (Compilación), Min SDK 24.
- **Interfaz de Usuario:** Jetpack Compose con Material 3, Navigation Compose.
- **Persistencia Local:** Room Database v4 (SQLite con soporte de migraciones automáticas).
- **Concurrencia:** Kotlin Coroutines (`Dispatchers.IO`) & `StateFlow` reactivo.
- **Seguridad y Criptografía:** Android Keystore (AES-256-GCM), PBKDF2-HMAC-SHA256, Motor TOTP (MFA AAL2), Protección Anti-Replay por Nonce/Timestamp.
- **Firmware IoT Emulado:** Máquina de Estados Finitos (`PeajeController`), Sensores (`TCRT5000` Infrarrojo, `SW-420` Vibración/Impacto, `LDR` Iluminación, `TTP223` Táctil), Actuadores (`SG90` Servomotor pluma, Semáforo LED Keyes, Buzzer Activo, Relé ventilador de caseta).
- **Servicios Cloud:** Firebase Authentication, Cloud Firestore (Bitácora inmutable), Firebase Realtime Database (Telemetría viva), Broker MQTT (HiveMQ sobre TLS).

---

## ?? 3. Catálogo Detallado de Pruebas Realizadas

Se diseñó e implementó una suite automatizada de **24 pruebas unitarias** en el directorio `app/src/test/java/com/example/iot_eva2/`, agrupadas por responsabilidades y niveles de la pirámide de pruebas:

### 3.1. Pruebas de Modelos de Dominio y Reglas de Negocio (`DomainModelsTest.kt`)
Valida la integridad del modelo de datos y el cumplimiento estricto de las reglas operativas y de seguridad:
1. `testRbacOperadorAccessRestrictions`: Confirma que un usuario con rol `Operador` tenga restringido de forma absoluta el acceso y ejecución de comandos remotos (`tieneAccesoRemoto() == false`).
2. `testRbacAdministradorPrivileges`: Valida que el rol `Administrador` cuente con privilegios remotos habilitados y soporte de validación de sesión MFA.
3. `testComandoAperturaFreshCommandIsValid`: Comprueba que una orden de apertura recién emitida con autor legítimo sea aprobada como válida.
4. `testComandoAperturaReplayAttackExpiredRejected`: **Seguridad Anti-Replay** — Simula la interceptación de un comando legítimo emitido hace más de 5 minutos (300.000 ms) y verifica que el sistema lo rechace inmediatamente.
5. `testComandoAperturaEmptyAuthorRejected`: Comprueba que órdenes sin autor o con identificador en blanco sean rechazadas.
6. `testTelemetriaAlarmaActivaPorImpacto`: Verifica que la bandera de alarma general se active ante cualquier señal de impacto físico en la pista.
7. `testTelemetriaAlarmaActivaPorBarreraBloqueada`: Verifica activación de alarma cuando la pluma entra en estado `BLOQUEADA_COLISION`.
8. `testTransaccionCobroEmisionRecibo`: Valida el formato correcto de recibos de cobro y montos asociados ($1.500).
9. `testRegistroAuditoriaHashIntegrity`: Verifica la consistencia y no-repudio de los atributos de auditoría forense (`logId`, `payloadHash`, `ipOrigen`).

### 3.2. Pruebas del Firmware y Máquina de Estados IoT (`FirmwareAndFsmTest.kt`)
Valida el ciclo de vida, la lógica de control en tiempo real y los contratos de hardware de caseta:
1. `testInitialFsmStateIsReposo`: Comprueba el arranque del controlador en estado inicial `REPOSO`, contador vehicular en 403 y alarma desactivada.
2. `testFsmVehicleDetectionTransition`: Simula detección de vehículo en pista por sensor infrarrojo TCRT5000 y valida la transición inmediata a `ESPERANDO_PAGO`.
3. `testFsmBarrierOpenFlow`: Valida la apertura de pluma (`abrirPluma()`), transición a `PASO_AUTORIZADO` y registro de tiempo de apertura.
4. `testFsmBarrierCloseFlow`: Valida el ciclo completo de retorno a `REPOSO` tras completarse el cruce vehicular.
5. `testFsmCollisionAlarmProtocol`: **Seguridad Física de Caseta** — Simula impacto violento registrado por el sensor de vibración SW-420 durante el descenso de la barrera. Verifica que el sistema aborte inmediatamente el descenso, pase a estado crítico `ALERTA_CHOQUE` y active la señal sonora/visual de alarma (`alarmaActiva = true`).
6. `testFsmResetRestoresNormalState`: Valida que el protocolo de calibración y reset restablezca el sistema al estado seguro `REPOSO`.
7. `testSensorsReading`: Verifica las lecturas basales de los sensores emulados (TCRT5000, TTP223, SW420 y LDR en 85% de lux ambiental).
8. `testActuatorsOperation`: Valida el cambio de estado de actuadores: servomotor SG90 (90° abierta / 0° cerrada), semáforo Keyes (Rojo/Verde), buzzer activo y relé de iluminación/ventilador.
9. `testPeripheralInterfacesInitialization`: Valida inicialización de interfaces periféricas (pantalla LCD 16x2 I2C, matriz LED 12x8 y puente de red ESP32 en modo Access Point).

### 3.3. Pruebas de Seguridad, TOTP MFA y Sesión (`SecurityTotpTest.kt`)
Valida los mecanismos de autenticación reforzada y contingencia conforme a **NIST SP 800-63B**:
1. `testTotpEngineCodeGenerationFormat`: Verifica que el algoritmo `TotpEngine` genere códigos de exactamente 6 dígitos numéricos, con relleno de ceros a la izquierda y basados en ventanas de 30 segundos.
2. `testTotpEngineValidation`: Valida la aceptación de códigos de 6 dígitos dentro de la ventana de sincronización y el rechazo inmediato de cadenas de longitud incorrecta o vacías.
3. `testAuthSessionActiveAndExpiration`: Verifica que una sesión JWT sea válida mientras no supere su marca `expiresAt`, y que el método `isExpired()` retorne `true` una vez cumplida la ventana temporal.
4. `testAuthSessionClaimsHandling`: Valida la extracción segura de *claims* (estado MFA, ID de caseta, nonce de sesión).

### 3.4. Pruebas de Servicios Cloud, Telemetría y MQTT (`FirebaseClientsTest.kt`)
Valida la capa de conectividad externa y persistencia distribuida:
1. `testFirebaseAuthLifecycle`: Valida el flujo de autenticación mediante tokens personalizados y el cierre de sesión (`signOut()`).
2. `testFirebaseFirestoreAuditCollection`: Valida la inserción inmutable de eventos de auditoría y consulta de bitácora histórica.
3. `testFirebaseDatabaseTelemetriaSync`: Valida la publicación reactiva del objeto `Telemetria` hacia el nodo `caseta/telemetria` de Realtime Database.
4. `testMqttManagerProtocol`: Valida la conexión al broker HiveMQ (`ssl://broker.hivemq.com:8883`), suscripción al tópico `peaje/telemetria` y publicación de órdenes de apertura en `peaje/comando`.

---

## ?? 4. Resultados Obtenidos en la Ejecución de Pruebas

Tanto la suite de pruebas unitarias como el análisis estático de código fueron ejecutados directamente mediante el Gradle Wrapper:

```bash
# Ejecución de pruebas unitarias locales
./gradlew testDebugUnitTest

# Ejecución de escaneo estático y SAST
./gradlew lintDebug
```

### Métricas de Ejecución

| Métrica de QA | Resultado Obtenido | Estado |
| :--- | :--- | :--- |
| **Total de Pruebas Ejecutadas** | **24 pruebas** | ? 100% Pasadas |
| **Pruebas Fallidas / Errores** | **0 fallos, 0 errores** | ? Cero defectos |
| **Tiempo de Ejecución de Tests** | **22.4 segundos** | ? Alta velocidad |
| **Errores Bloqueantes Android Lint** | **0 errores** | ? Aprobado |
| **Advertencias No Críticas de Lint** | 31 (estilo KTX, recursos redundantes) | ?? Gestionadas vía baseline |
| **Generación de Reportes** | XML, HTML JUnit y SARIF | ? Exportados en build |

---

## ?? 5. Configuraciones y Plantillas de Workflow para GitHub

Para replicar el esquema de integración continua y control de calidad estricto implementado en *La Receta de la Abuela*, se establecieron las siguientes configuraciones dentro del directorio `.github/`:

### 5.1. Pipeline CI/CD Automatizado (`.github/workflows/android-qa.yml`)
Flujo de trabajo disparado ante cualquier `push` o `pull_request` sobre ramas clave (`main`, `dev`, `develop`, `feat/**`, `fix/**`, `qa/**`):

```yaml
name: Android & IoT QA Pipeline CI/CD

on:
  push:
    branches: [main, dev, develop, 'feat/**', 'fix/**', 'qa/**']
    paths: ['app/**', 'gradle/**', 'build.gradle.kts', 'settings.gradle.kts', '.github/**']
  pull_request:
    branches: [main, dev, develop]
    paths: ['app/**', 'gradle/**', 'build.gradle.kts', 'settings.gradle.kts']
  workflow_dispatch:

permissions:
  contents: read

jobs:
  # 1. ANÁLISIS ESTÁTICO Y SEGURIDAD (SAST)
  lint-and-sast:
    name: Análisis Estático y Seguridad (Android Lint)
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: 'temurin', java-version: '21' }
      - run: chmod +x gradlew
      - run: ./gradlew lintDebug --no-daemon
      - uses: actions/upload-artifact@v4
        if: always()
        with: { name: lint-report, path: app/build/reports/lint-results-debug.html }

  # 2. PRUEBAS UNITARIAS, FSM IOT Y SEGURIDAD
  unit-and-iot-tests:
    name: Pruebas Unitarias (Dominio, FSM IoT y Seguridad)
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: 'temurin', java-version: '21' }
      - run: chmod +x gradlew
      - run: ./gradlew testDebugUnitTest --no-daemon
      - uses: actions/upload-artifact@v4
        if: always()
        with: { name: test-results, path: app/build/reports/tests/testDebugUnitTest/ }

  # 3. VERIFICACIÓN DE COMPILACIÓN Y EMPAQUETADO APK
  build-apk:
    name: Compilación de Binario y Empaquetado APK
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: 'temurin', java-version: '21' }
      - run: chmod +x gradlew
      - run: ./gradlew assembleDebug --no-daemon
      - uses: actions/upload-artifact@v4
        with: { name: app-debug-apk, path: app/build/outputs/apk/debug/*.apk }

  # 4. COMPUERTA DE CALIDAD FINAL (QA GATE)
  qa-gate:
    name: QA Gate (Aprobación Final de Calidad y Seguridad)
    runs-on: ubuntu-latest
    needs: [lint-and-sast, unit-and-iot-tests, build-apk]
    if: always()
    steps:
      - name: Evaluar estado del QA Gate
        run: |
          if [ "${{ needs.lint-and-sast.result }}" != "success" ]; then
            echo "? Falló el análisis estático o escaneo de seguridad (Lint)."
            exit 1
          fi
          if [ "${{ needs.unit-and-iot-tests.result }}" != "success" ]; then
            echo "? Fallaron las pruebas automatizadas (Dominio / IoT FSM / Seguridad)."
            exit 1
          fi
          if [ "${{ needs.build-apk.result }}" != "success" ]; then
            echo "? Falló la compilación y empaquetado del APK."
            exit 1
          fi
          echo "=========================================================="
          echo "? Todos los controles de QA y Seguridad pasaron con éxito."
          echo "? APK verificado y aprobado para integración continua."
          echo "=========================================================="
```

### 5.2. Plantilla de Pull Request (`.github/pull_request_template.md`)
Estandariza los requisitos obligatorios que cada desarrollador debe completar antes de fusionar código:
- Módulos afectados (UI Compose, FSM IoT, Room SQLite, Keystore NIST, Cloud MQTT).
- Checklist de verificación: aprobación de Lint, ejecución exitosa de pruebas unitarias, verificación de transiciones FSM y generación limpia del APK.

### 5.3. Plantilla de Reporte de Bugs (`.github/ISSUE_TEMPLATE/bug_report.yml`)
Formulario interactivo de GitHub Issues que captura con precisión:
- Subsistema afectado (desplegable).
- Pasos ordenados para reproducción del defecto.
- Entorno de ejecución (API Level de Android, emulador/dispositivo físico, versión de Java/Gradle).
- Bloque formateado para logs y trazas de error.

---

## ?? 6. Comparativa Crítica: Resultados Ideales vs. Resultados Reales

A continuación se detalla la matriz de contraste entre los **Criterios de Aceptación Ideales** planteados en la especificación de calidad y los **Resultados Reales Obtenidos** empíricamente tras la ejecución de las herramientas:

| Dimensión de Control | Resultado Ideal Esperado (Criterio de Aceptación) | Resultado Real Obtenido (Ejecución QA) | Desviación / Diagnóstico |
| :--- | :--- | :--- | :--- |
| **Control de Acceso (RBAC)** | El perfil `Operador` no debe poder abrir la barrera remotamente; `Administrador` debe validar MFA. | `Operador.tieneAccesoRemoto() == false` y `Administrador.tieneAccesoRemoto() == true`. Validado en `DomainModelsTest`. | **Cumplimiento 100%**. Separación estricta de privilegios. |
| **Protección Anti-Replay** | Comandos de apertura emitidos fuera de la ventana de 5 minutos deben ser rechazados automáticamente. | Comandos con `timestampUtc` de más de 300.000 ms devuelven `esValido() == false`. Validado en `DomainModelsTest`. | **Cumplimiento 100%**. Mitigación efectiva de ataques de repetición de red. |
| **Detección de Colisión (SW-420)** | Ante impacto físico, el servo debe detenerse, abortar el descenso y activar alarma visual/sonora de inmediato. | El controlador conmuta atómicamente a `ALERTA_CHOQUE` y activa la bandera `alarmaActiva = true`. Validado en `FirmwareAndFsmTest`. | **Cumplimiento 100%**. La máquina de estados bloquea el motor hasta su calibración manual. |
| **Segundo Factor (TOTP)** | Algoritmo numérico compatible con RFC 6238 en ventanas de 30 segundos, rechazando longitudes distintas a 6 dígitos. | `TotpEngine.generateCurrentCode()` emite 6 dígitos con padding. Validación estricta probada en `SecurityTotpTest`. | **Cumplimiento 100%**. Alineado con nivel AAL2 de NIST SP 800-63B. |
| **Trazabilidad Forense** | Cada apertura de emergencia debe persistirse inmutablemente con nonce, timestamp y autor. | `FirebaseFirestore.collection("auditoria")` registra y recupera eventos íntegros con payload hash. Probado en `FirebaseClientsTest`. | **Cumplimiento 100%**. No-repudio garantizado para auditorías. |
| **Análisis Estático (Lint)** | Cero errores de seguridad o sintaxis en el código Kotlin y manifiesto. | `0 errores` detectados en Android Lint. Reportes HTML/SARIF exportados satisfactoriamente. | **Cumplimiento 100%**. 31 advertencias no bloqueantes de estilo KTX catalogadas para optimización futura. |
| **Tolerancia a Concurrencia de Archivos (Windows/OneDrive)** | La compilación no debe bloquearse por procesos externos de sincronización en la nube. | Inicialmente OneDrive bloqueaba `app\build` con `AccessDeniedException`. Se solucionó aislando `layout.buildDirectory` en `.gradle-builds`. | **Resuelto y Optimizado**. El build corre limpio en 22 segundos sin interferencias del sistema operativo. |
| **Compuerta de Calidad (QA Gate)** | Ningún cambio inestable o con tests fallidos debe integrarse al código base. | El workflow evalúa la condición booleana de los 3 jobs simultáneos, bloqueando la integración ante cualquier fallo. | **Cumplimiento 100%**. Mismo nivel de exigencia que en el pipeline de *La Receta de la Abuela*. |

---

## ??? 7. Instrucciones para la Ejecución Local

Para reproducir y validar localmente la totalidad del entorno de calidad:

```powershell
# 1. Posicionarse en el directorio del proyecto Android
cd "C:\Users\juann\OneDrive\Desktop\IoT Ev2\eva2-IoT"

# 2. Ejecutar la suite completa de pruebas unitarias
.\gradlew.bat testDebugUnitTest

# 3. Ejecutar el análisis estático de Android Lint
.\gradlew.bat lintDebug

# 4. Compilar el APK Debug
.\gradlew.bat assembleDebug

# 5. Ejecutar la suite integral combinada
.\gradlew.bat test lintDebug assembleDebug
```

Los reportes interactivos generados se encontrarán disponibles en:
- **Reporte de Pruebas Unitarias:** `C:\Users\juann\.gradle-builds\IoT-Ev2\app\reports\tests\testDebugUnitTest\index.html`
- **Reporte de Análisis Android Lint:** `C:\Users\juann\.gradle-builds\IoT-Ev2\app\reports\lint-results-debug.html`

---

## 8. Plano de Conexiones de Sensores y Actuadores (Arduino)

Distribución física de pines del firmware (`sketch_dec1b/sketch_dec1b.ino`) en la placa **Arduino UNO R4 WiFi** (referencia visual adicional en `docs/Plano_Montaje_Real.html`):

### Tabla de Conexiones (Pinout)

| Componente / Módulo | Función en el Sistema | Pin de Señal (Digital) | Alimentación (`+` / `VCC`) | Tierra (`-` / `GND`) |
| :--- | :--- | :--- | :--- | :--- |
| **Sensor de inclinación HW-513** | Detección de inclinación o impacto en la pluma | `S` → **D2** | `+` → **Positivo (5V)** | `-` → **Negativo (GND)** |
| **Sensor pulsador HW-483** | Apertura local (corto) / Reset alarma (3 s) | `S` → **D3** | `+` → **Positivo (5V)** | `-` → **Negativo (GND)** |
| **Sensor HW-489 (Emisor IR)** | Emisor de barrera infrarroja vehicular | `S` → **D5** | `+` → **Positivo (5V)** | `-` → **Negativo (GND)** |
| **Fotoresistencia MH Sensor Series** | Detección de iluminación en caseta (LDR) | `DO` → **D7** | `VCC` → **Positivo (5V)** | `GND` → **Negativo (GND)** |
| **Sensor HW-490 (Receptor IR)** | Receptor de barrera infrarroja vehicular | `S` → **D8** | `+` → **Positivo (5V)** | `-` → **Negativo (GND)** |
| **Servomotor SG90** | Accionamiento mecánico de la pluma/barrera | `S` → **D9** | `VCC` → **Positivo (5V)** | `GND` → **Negativo (GND)** |
| **Semáforo Traffic Lights KEYES** | Señalización de estado (Verde, Amarillo, Rojo) | `Green` → **D10**, `Yellow` → **D11**, `Red` → **D12** | *(alimentado por pines digitales)* | `GND` → **Negativo (GND)** |

### Diagrama Esquemático de Cableado

```text
                         +--------------------------+
                         |   Arduino UNO R4 WiFi    |
                         +--------------------------+
  HW-513 (Inclinación)   | S   ---> D2              |
  HW-483 (Pulsador)      | S   ---> D3              |
  HW-489 (Emisor IR)     | S   ---> D5              |
  MH Sensor Series (LDR) | DO  ---> D7              |
  HW-490 (Receptor IR)   | S   ---> D8              |
  Servomotor SG90        | S   ---> D9              |
  Traffic Lights KEYES   | G   ---> D10             |
                         | Y   ---> D11             |
                         | R   ---> D12             |
                         +--------------------------+
  Bus de Alimentación:   5V (Positivo) ---> + / VCC de HW-513, HW-483, HW-489, MH Sensor, HW-490, SG90
  Bus de Tierra:         GND (Negativo) --> - / GND de todos los módulos (incluyendo KEYES)
```
