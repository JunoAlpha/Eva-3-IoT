/*
 * Smart Gateway Peaje - Firmware Arduino UNO R4 WiFi
 * ---------------------------------------------------
 * Sensores / actuadores:
 *   - Barrera IR HW-489 (Emisor) + HW-490 (Receptor) -> detecta vehiculo cuando el haz se corta
 *   - Sensor de inclinacion HW-513                    -> detecta inclinacion o impacto en la pluma
 *   - Fotoresistencia MH Sensor Series (DO digital)   -> verifica iluminacion en la caseta
 *   - Pulsador HW-483 (activo en HIGH)                -> apertura local (corto) / reset alarma (3 s)
 *   - Servo SG90                                      -> pluma de la barrera
 *   - Semaforo KEYES (Verde, Amarillo, Rojo)
 *
 * (Sin buzzer, sin LED fisico de luz de caseta y sin interruptor fisico de mantenimiento)
 *
 * Conexiones:
 *   D2  HW-513 (Inclinacion)   : S -> D2, + -> 5V, - -> GND
 *   D3  HW-483 (Pulsador)      : S -> D3, + -> 5V, - -> GND
 *   D5  HW-489 (Emisor IR)     : S -> D5, + -> 5V, - -> GND
 *   D7  MH Sensor Series (LDR) : DO -> D7, VCC -> 5V, GND -> GND
 *   D8  HW-490 (Receptor IR)   : S -> D8, + -> 5V, - -> GND
 *   D9  Servo SG90             : S -> D9, VCC -> 5V, GND -> GND
 *   D10 KEYES LED Verde        : Green  -> D10, GND -> GND
 *   D11 KEYES LED Amarillo     : Yellow -> D11, GND -> GND
 *   D12 KEYES LED Rojo         : Red    -> D12, GND -> GND
 *
 * Semaforo:
 *   Rojo fijo        : via libre, barrera cerrada
 *   Amarillo fijo    : vehiculo detectado, esperando autorizacion
 *   Verde fijo       : paso autorizado (barrera abierta)
 *   Rojo parpadeante : alarma de inclinacion/impacto (HW-513)
 *
 * API HTTP (puerto 80) consumida por la app Android:
 *   GET  /api/telemetry        -> JSON con el estado de todos los sensores
 *   POST /api/barrier/open     -> abre la pluma (cierre automatico cuando el auto pasa)
 *   POST /api/barrier/close    -> cierra la pluma (solo si el haz IR esta libre)
 *   POST /api/lights/on        -> actualiza estado logico light_on = true
 *   POST /api/lights/off       -> actualiza estado logico light_on = false
 *   POST /api/lights/toggle    -> conmuta estado logico light_on
 *   POST /api/alarm/reset      -> desbloquea la barrera y recalibra HW-513
 *   POST /api/alarm/test       -> dispara la alarma de impacto (prueba)
 */

#include "WiFiS3.h"
#include <Servo.h>

// ------------------------- Configuracion Wi-Fi -------------------------
char ssid[] = "TU_SSID_WIFI";       // Nombre de tu red
char pass[] = "TU_CLAVE_WIFI";       // Clave de tu red

// ------------------------- Pines -------------------------
const int pinInclinacion   = 2;   // HW-513 (S -> D2)
const int pinPulsador      = 3;   // HW-483 (S -> D3)
const int pinIREmisor      = 5;   // HW-489 (S -> D5)
const int pinLDR           = 7;   // MH Sensor Series (DO -> D7)
const int pinIRReceptor    = 8;   // HW-490 (S -> D8)
const int pinServo         = 9;   // Servo SG90 (S -> D9)
const int pinLedVerde      = 10;  // KEYES Green  -> D10
const int pinLedAmarillo   = 11;  // KEYES Yellow -> D11
const int pinLedRojo       = 12;  // KEYES Red    -> D12

// ------------------------- Configuracion IR (HW-489 / HW-490) -------------------------
// true  : receptor demodulador 38 kHz (HW-490 / KY-022 / TSOP1838). El emisor
//         HW-489 se pulsa a 38 kHz en rafagas.
// false : receptor simple sin demodulador; el emisor queda encendido continuo.
const bool IR_MODULADO = true;
// La salida del receptor esta en LOW cuando recibe el haz (normal en HW-490/KY-022).
const bool RECEPTOR_ACTIVO_EN_LOW = true;

const unsigned long IR_PERIODO_MUESTREO_MS = 25;   // cada cuanto se mide el haz
const int IR_MUESTRAS_DETECCION = 3;               // muestras cortadas seguidas para "vehiculo"
const int IR_MUESTRAS_LIBERACION = 6;              // muestras libres seguidas para "via libre"
const unsigned long IR_TIEMPO_FALLA_MS = 60000;    // haz cortado > 60 s => posible desalineacion

// ------------------------- Configuracion LDR (MH Sensor Series DO) -------------------------
// En modulos LM393 (MH Sensor Series), DO entrega HIGH en oscuridad y LOW con luz.
const bool LDR_OSCURO_EN_HIGH = true;
const int LDR_UMBRAL_FALLA = 20;                   // % minimo con estado logico encendido

// ------------------------- Configuracion pulsador (HW-483) -------------------------
const bool PULSADOR_ACTIVO_EN_HIGH = true;
const unsigned long PULSADOR_ANTIRREBOTE_MS = 30;
const unsigned long PULSADOR_CORTO_MAX_MS = 1000;  // pulsacion corta => apertura local
const unsigned long PULSADOR_LARGO_MS = 3000;      // mantener 3 s => reset de alarma

// ------------------------- Configuracion barrera -------------------------
const int ANGULO_CERRADA = 0;
const int ANGULO_ABIERTA = 90;
const unsigned long CIERRE_TRAS_PASO_MS = 1500;    // espera tras pasar el auto
const unsigned long TIMEOUT_SIN_PASO_MS = 15000;   // cierra si nadie pasa

// ------------------------- Configuracion inclinacion / impacto (HW-513) -------------------------
const unsigned long INCL_VENTANA_MS = 300;           // ventana de conteo de cambios
const unsigned long INCL_MIN_CAMBIOS = 4;            // cambios en la ventana para "impacto"
const unsigned long INCL_SOSTENIDA_MS = 200;         // inclinacion continua para "alarma"
const unsigned long INCL_IGNORAR_TRAS_MOVER_MS = 400;// el propio servo hace vibrar la pluma
const unsigned long VENTANA_DESCENSO_MS = 1500;      // impacto tras cerrar => se aborta el descenso

WiFiServer server(80);
Servo servoBarrera;

// ------------------------- Estado -------------------------
enum EstadoPeaje { REPOSO, VEHICULO_DETECTADO, PASO_AUTORIZADO, ALERTA_CHOQUE };
EstadoPeaje estado = REPOSO;

enum ResultadoApertura { APERTURA_OK, BLOQUEO_ALARMA, BLOQUEO_MANTENIMIENTO };

// IR
bool vehiculoDetectado = false;
int contadorCortado = 0;
int contadorLibre = 0;
unsigned long inicioCorte = 0;
unsigned long ultimoMuestreoIR = 0;

// Barrera
int anguloBarrera = ANGULO_CERRADA;
bool barreraAbierta = false;
bool autoPasoDuranteApertura = false;
bool autoEntroDuranteApertura = false;
unsigned long tiempoApertura = 0;
unsigned long tiempoCierre = 0;
unsigned long tiempoLiberacion = 0;
unsigned long ultimoMovimiento = 0;

// Inclinacion / alarma (HW-513)
volatile unsigned long cambiosInclinacion = 0;
unsigned long inicioVentanaIncl = 0;
int estadoReposoInclinacion = LOW;
unsigned long inicioInclinado = 0;
bool inclinacionActiva = false;
bool alarmaImpacto = false;

// Pulsador (HW-483)
int lecturaPulsador = PULSADOR_ACTIVO_EN_HIGH ? LOW : HIGH;
int pulsadorEstable = PULSADOR_ACTIVO_EN_HIGH ? LOW : HIGH;
unsigned long cambioPulsador = 0;
unsigned long inicioPresion = 0;
bool pulsacionLargaHecha = false;

// Estado logico mantenido para compatibilidad JSON con la app Android
bool luzEncendida = true;
bool mantenimiento = false;
unsigned long contadorVehiculos = 0;
unsigned long aperturasLocales = 0;

// =====================================================================
//                              SENSOR IR
// =====================================================================

// Lee el receptor HW-490 y devuelve true si el haz del emisor HW-489 llega al receptor.
bool hazRecibido() {
  if (!IR_MODULADO) {
    int v = digitalRead(pinIRReceptor);
    return RECEPTOR_ACTIVO_EN_LOW ? (v == LOW) : (v == HIGH);
  }

  // Rafaga de ~24 ciclos a 38 kHz (periodo 26 us). Se muestrea el receptor
  // a mitad de la rafaga, cuando el demodulador ya activo su salida.
  // (No se deshabilitan interrupciones: el modulo WiFi del R4 usa UART.)
  bool recibido = false;
  for (int i = 0; i < 24; i++) {
    digitalWrite(pinIREmisor, HIGH);
    delayMicroseconds(12);
    digitalWrite(pinIREmisor, LOW);
    delayMicroseconds(12);
    if (i == 18) {
      int v = digitalRead(pinIRReceptor);
      recibido = RECEPTOR_ACTIVO_EN_LOW ? (v == LOW) : (v == HIGH);
    }
  }
  digitalWrite(pinIREmisor, LOW);
  return recibido;
}

void onVehiculoLlega();
void onVehiculoSale();

void actualizarSensorIR() {
  if (millis() - ultimoMuestreoIR < IR_PERIODO_MUESTREO_MS) return;
  ultimoMuestreoIR = millis();

  bool haz = hazRecibido();
  if (!haz) {
    contadorLibre = 0;
    if (contadorCortado < IR_MUESTRAS_DETECCION) contadorCortado++;
    if (!vehiculoDetectado && contadorCortado >= IR_MUESTRAS_DETECCION) {
      vehiculoDetectado = true;
      inicioCorte = millis();
      onVehiculoLlega();
    }
  } else {
    contadorCortado = 0;
    if (contadorLibre < IR_MUESTRAS_LIBERACION) contadorLibre++;
    if (vehiculoDetectado && contadorLibre >= IR_MUESTRAS_LIBERACION) {
      vehiculoDetectado = false;
      onVehiculoSale();
    }
  }
}

bool fallaIR() {
  return vehiculoDetectado && (millis() - inicioCorte > IR_TIEMPO_FALLA_MS);
}

// =====================================================================
//                       LOGICA DE PEAJE (no bloqueante)
// =====================================================================

void moverBarrera(int angulo) {
  if (angulo != anguloBarrera) ultimoMovimiento = millis();
  anguloBarrera = angulo;
  servoBarrera.write(angulo);
}

void onVehiculoLlega() {
  Serial.println("IR: vehiculo detectado");
  if (barreraAbierta) {
    autoEntroDuranteApertura = true;
  } else if (!alarmaImpacto) {
    estado = VEHICULO_DETECTADO;
  }
}

void onVehiculoSale() {
  Serial.println("IR: via libre");
  if (barreraAbierta && autoEntroDuranteApertura) {
    autoPasoDuranteApertura = true;
    tiempoLiberacion = millis();
    contadorVehiculos++;
  } else if (!barreraAbierta && !alarmaImpacto) {
    estado = REPOSO;
  }
}

ResultadoApertura abrirBarrera() {
  if (alarmaImpacto) return BLOQUEO_ALARMA;
  if (mantenimiento) return BLOQUEO_MANTENIMIENTO;
  moverBarrera(ANGULO_ABIERTA);
  barreraAbierta = true;
  autoEntroDuranteApertura = vehiculoDetectado;
  autoPasoDuranteApertura = false;
  tiempoApertura = millis();
  estado = PASO_AUTORIZADO;
  Serial.println("Barrera ABIERTA");
  return APERTURA_OK;
}

bool cerrarBarrera() {
  if (vehiculoDetectado || alarmaImpacto) return false;  // seguridad
  moverBarrera(ANGULO_CERRADA);
  barreraAbierta = false;
  autoEntroDuranteApertura = false;
  autoPasoDuranteApertura = false;
  tiempoCierre = millis();
  estado = vehiculoDetectado ? VEHICULO_DETECTADO : REPOSO;
  Serial.println("Barrera CERRADA");
  return true;
}

void actualizarBarrera() {
  if (!barreraAbierta || alarmaImpacto) return;
  unsigned long ahora = millis();
  if (autoPasoDuranteApertura && !vehiculoDetectado &&
      ahora - tiempoLiberacion >= CIERRE_TRAS_PASO_MS) {
    cerrarBarrera();
  } else if (!autoEntroDuranteApertura && !vehiculoDetectado &&
             ahora - tiempoApertura >= TIMEOUT_SIN_PASO_MS) {
    cerrarBarrera();
  }
}

// ------------------------- Alarma de inclinacion / impacto (HW-513) -------------------------

void isrInclinacion() {
  cambiosInclinacion++;
}

void calibrarInclinacion() {
  estadoReposoInclinacion = digitalRead(pinInclinacion);
  inclinacionActiva = false;
  inicioInclinado = 0;
  cambiosInclinacion = 0;
  inicioVentanaIncl = millis();
}

void activarAlarma() {
  if (alarmaImpacto) return;
  alarmaImpacto = true;
  estado = ALERTA_CHOQUE;
  // Si la pluma estaba bajando (o abierta), se revierte hacia arriba para no
  // seguir golpeando; si llevaba rato cerrada, se mantiene cerrada.
  if (barreraAbierta || millis() - tiempoCierre < VENTANA_DESCENSO_MS) {
    moverBarrera(ANGULO_ABIERTA);
    barreraAbierta = true;
  }
  Serial.println("ALARMA: inclinacion o impacto en la barrera (HW-513)");
}

void resetAlarma() {
  if (!alarmaImpacto) return;
  alarmaImpacto = false;
  calibrarInclinacion();
  Serial.println("Alarma reiniciada");
  if (barreraAbierta) {
    // Vuelve al ciclo normal: se cierra cuando la via quede libre.
    autoEntroDuranteApertura = vehiculoDetectado;
    autoPasoDuranteApertura = false;
    tiempoApertura = millis();
    estado = PASO_AUTORIZADO;
  } else {
    estado = vehiculoDetectado ? VEHICULO_DETECTADO : REPOSO;
  }
}

void actualizarInclinacion() {
  unsigned long ahora = millis();
  bool ignorarPorServo = (ahora - ultimoMovimiento < INCL_IGNORAR_TRAS_MOVER_MS);

  // 1) Deteccion por inclinacion sostenida respecto al estado de reposo
  int lectura = digitalRead(pinInclinacion);
  if (ignorarPorServo) {
    inclinacionActiva = false;
  } else if (lectura != estadoReposoInclinacion) {
    if (!inclinacionActiva) {
      inclinacionActiva = true;
      inicioInclinado = ahora;
    } else if (ahora - inicioInclinado >= INCL_SOSTENIDA_MS) {
      activarAlarma();
    }
  } else {
    inclinacionActiva = false;
  }

  // 2) Deteccion por golpes/vibracion rapida (varios cambios en la ventana)
  if (ahora - inicioVentanaIncl < INCL_VENTANA_MS) return;
  inicioVentanaIncl = ahora;
  unsigned long cambios = cambiosInclinacion;
  cambiosInclinacion = 0;
  if (ignorarPorServo) return;
  if (cambios >= INCL_MIN_CAMBIOS) activarAlarma();
}

// ------------------------- Pulsador (HW-483) -------------------------

bool pulsadorPresionado(int lectura) {
  return PULSADOR_ACTIVO_EN_HIGH ? (lectura == HIGH) : (lectura == LOW);
}

void actualizarPulsador() {
  int lectura = digitalRead(pinPulsador);
  if (lectura != lecturaPulsador) {
    lecturaPulsador = lectura;
    cambioPulsador = millis();
  }
  if (millis() - cambioPulsador > PULSADOR_ANTIRREBOTE_MS && lectura != pulsadorEstable) {
    pulsadorEstable = lectura;
    if (pulsadorPresionado(pulsadorEstable)) {
      inicioPresion = millis();
      pulsacionLargaHecha = false;
    } else if (!pulsacionLargaHecha && millis() - inicioPresion < PULSADOR_CORTO_MAX_MS) {
      if (abrirBarrera() == APERTURA_OK) {
        aperturasLocales++;
        Serial.println("Apertura local desde la caseta (HW-483)");
      } else {
        Serial.println("Apertura local rechazada (alarma activa)");
      }
    }
  }
  if (pulsadorPresionado(pulsadorEstable) && !pulsacionLargaHecha &&
      millis() - inicioPresion >= PULSADOR_LARGO_MS) {
    pulsacionLargaHecha = true;
    resetAlarma();
  }
}

// ------------------------- Semaforo KEYES y LDR MH -------------------------

const char* semaforoTexto() {
  if (alarmaImpacto) return "RED_BLINK";
  if (mantenimiento && !barreraAbierta) return "YELLOW_BLINK";
  if (barreraAbierta) return "GREEN";
  if (vehiculoDetectado) return "YELLOW";
  return "RED";
}

void actualizarSemaforo() {
  bool parpadeo = (millis() / 400) % 2;
  bool r = false, a = false, v = false;
  if (alarmaImpacto) r = parpadeo;
  else if (mantenimiento && !barreraAbierta) a = parpadeo;
  else if (barreraAbierta) v = true;
  else if (vehiculoDetectado) a = true;
  else r = true;
  digitalWrite(pinLedRojo, r ? HIGH : LOW);
  digitalWrite(pinLedAmarillo, a ? HIGH : LOW);
  digitalWrite(pinLedVerde, v ? HIGH : LOW);
}

void setLuz(bool on) {
  // Sin LED fisico de caseta: solo mantiene el estado logico para la app Android.
  luzEncendida = on;
}

int leerLdrPorcentaje() {
  int lectura = digitalRead(pinLDR);
  bool oscuro = LDR_OSCURO_EN_HIGH ? (lectura == HIGH) : (lectura == LOW);
  return oscuro ? 0 : 100;
}

const char* estadoTexto() {
  switch (estado) {
    case VEHICULO_DETECTADO: return "VEHICULO_DETECTADO";
    case PASO_AUTORIZADO:    return "PASO_AUTORIZADO";
    case ALERTA_CHOQUE:      return "ALERTA_CHOQUE";
    default:                 return "REPOSO";
  }
}

// =====================================================================
//                              SERVIDOR HTTP
// =====================================================================

void enviarJson(WiFiClient& client, int codigo, const String& json) {
  client.print("HTTP/1.1 ");
  client.print(codigo);
  client.println(codigo == 200 ? " OK" : (codigo == 409 ? " Conflict" : " Not Found"));
  client.println("Content-Type: application/json");
  client.println("Access-Control-Allow-Origin: *");
  client.print("Content-Length: ");
  client.println(json.length());
  client.println("Connection: close");
  client.println();
  client.print(json);
}

String telemetriaJson() {
  int ldr = leerLdrPorcentaje();
  String j = "{";
  j += "\"ir_detected\":";   j += vehiculoDetectado ? "true" : "false";
  j += ",\"ir_fault\":";     j += fallaIR() ? "true" : "false";
  j += ",\"ldr_percent\":";  j += ldr;
  j += ",\"ldr_fault\":";    j += (luzEncendida && ldr < LDR_UMBRAL_FALLA) ? "true" : "false";
  j += ",\"barrier_deg\":";  j += anguloBarrera;
  j += ",\"light_on\":";     j += luzEncendida ? "true" : "false";
  j += ",\"impact\":";       j += alarmaImpacto ? "true" : "false";
  j += ",\"maintenance\":";  j += mantenimiento ? "true" : "false";
  j += ",\"semaphore\":\"";  j += semaforoTexto(); j += "\"";
  j += ",\"vehicles\":";     j += contadorVehiculos;
  j += ",\"manual_opens\":"; j += aperturasLocales;
  j += ",\"state\":\"";      j += estadoTexto(); j += "\"";
  j += ",\"uptime_ms\":";    j += millis();
  j += "}";
  return j;
}

void atenderCliente(WiFiClient& client) {
  // Leer cabeceras con timeout (evita bloquear el loop con clientes lentos)
  String request = "";
  unsigned long inicio = millis();
  while (client.connected() && millis() - inicio < 1000) {
    if (client.available()) {
      char c = client.read();
      if (request.length() < 512) request += c;
      if (request.endsWith("\r\n\r\n")) break;
    } else {
      actualizarSensorIR();   // seguir midiendo mientras llega la peticion
    }
  }

  int fin = request.indexOf("\r\n");
  String linea = fin > 0 ? request.substring(0, fin) : request;

  if (linea.startsWith("GET /api/telemetry")) {
    enviarJson(client, 200, telemetriaJson());
  } else if (linea.startsWith("POST /api/barrier/open")) {
    ResultadoApertura r = abrirBarrera();
    if (r == APERTURA_OK) {
      enviarJson(client, 200, "{\"status\":\"OPENED\",\"barrier_deg\":" + String(anguloBarrera) + "}");
    } else if (r == BLOQUEO_ALARMA) {
      enviarJson(client, 409, "{\"status\":\"BLOCKED\",\"reason\":\"impact_alarm\"}");
    } else {
      enviarJson(client, 409, "{\"status\":\"BLOCKED\",\"reason\":\"maintenance\"}");
    }
  } else if (linea.startsWith("POST /api/barrier/close")) {
    if (cerrarBarrera()) {
      enviarJson(client, 200, "{\"status\":\"CLOSED\",\"barrier_deg\":0}");
    } else if (alarmaImpacto) {
      enviarJson(client, 409, "{\"status\":\"BLOCKED\",\"reason\":\"impact_alarm\"}");
    } else {
      enviarJson(client, 409, "{\"status\":\"BLOCKED\",\"reason\":\"vehicle_in_lane\"}");
    }
  } else if (linea.startsWith("POST /api/lights/on")) {
    setLuz(true);
    enviarJson(client, 200, "{\"light_on\":true}");
  } else if (linea.startsWith("POST /api/lights/off")) {
    setLuz(false);
    enviarJson(client, 200, "{\"light_on\":false}");
  } else if (linea.startsWith("POST /api/lights/toggle")) {
    setLuz(!luzEncendida);
    enviarJson(client, 200, String("{\"light_on\":") + (luzEncendida ? "true" : "false") + "}");
  } else if (linea.startsWith("POST /api/alarm/reset")) {
    resetAlarma();
    enviarJson(client, 200, "{\"impact\":false}");
  } else if (linea.startsWith("POST /api/alarm/test")) {
    activarAlarma();
    enviarJson(client, 200, "{\"impact\":true}");
  } else {
    enviarJson(client, 404, "{\"error\":\"not_found\"}");
  }

  delay(5);
  client.stop();
}

// =====================================================================
//                              SETUP / LOOP
// =====================================================================

void conectarWiFi() {
  Serial.print("Conectando a Wi-Fi...");
  while (WiFi.begin(ssid, pass) != WL_CONNECTED) {
    delay(1000);
    Serial.print(".");
  }
  Serial.println("\nConectado con exito.");
  Serial.print("IP del Arduino: ");
  Serial.println(WiFi.localIP()); // Esta IP se ingresa en la App Android
}

void setup() {
  Serial.begin(115200);
  pinMode(pinInclinacion, INPUT);
  pinMode(pinPulsador, INPUT);
  pinMode(pinIREmisor, OUTPUT);
  pinMode(pinLDR, INPUT);
  pinMode(pinIRReceptor, INPUT_PULLUP);
  pinMode(pinLedVerde, OUTPUT);
  pinMode(pinLedAmarillo, OUTPUT);
  pinMode(pinLedRojo, OUTPUT);

  digitalWrite(pinIREmisor, IR_MODULADO ? LOW : HIGH);  // modo continuo: emisor siempre encendido
  setLuz(true);

  servoBarrera.attach(pinServo);
  moverBarrera(ANGULO_CERRADA);

  // Prueba del semaforo KEYES: rojo, amarillo, verde
  digitalWrite(pinLedRojo, HIGH);     delay(300); digitalWrite(pinLedRojo, LOW);
  digitalWrite(pinLedAmarillo, HIGH); delay(300); digitalWrite(pinLedAmarillo, LOW);
  digitalWrite(pinLedVerde, HIGH);    delay(300); digitalWrite(pinLedVerde, LOW);

  // Autodiagnostico de la barrera IR (HW-489 / HW-490)
  int recibidas = 0;
  for (int i = 0; i < 10; i++) { if (hazRecibido()) recibidas++; delay(10); }
  Serial.print("Autotest IR: haz recibido en ");
  Serial.print(recibidas);
  Serial.println("/10 muestras");
  if (recibidas < 5) {
    Serial.println("AVISO: el receptor HW-490 no ve al emisor HW-489. Revisa alineacion, cableado o IR_MODULADO.");
  }

  conectarWiFi();
  server.begin();

  // Esperar que el servo asiente y calibrar estado de reposo del HW-513 antes de activar interrupcion
  delay(400);
  calibrarInclinacion();
  attachInterrupt(digitalPinToInterrupt(pinInclinacion), isrInclinacion, CHANGE);
}

void loop() {
  actualizarSensorIR();
  actualizarInclinacion();
  actualizarPulsador();
  actualizarBarrera();
  actualizarSemaforo();

  if (WiFi.status() != WL_CONNECTED) {
    conectarWiFi();
    server.begin();
  }

  WiFiClient client = server.available();
  if (client) {
    atenderCliente(client);
  }
}
