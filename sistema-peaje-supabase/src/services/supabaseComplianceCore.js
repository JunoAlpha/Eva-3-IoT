import crypto from 'node:crypto';

export const ROLES = Object.freeze({
  OPERADOR: 'OPERADOR',
  ADMIN: 'ADMIN',
  DEVICE_IOT: 'DEVICE_IOT',
});

export const OMITTED_HARDWARE_KEYS = Object.freeze([
  'microventilador',
  'ventilador',
  'fan',
  'FAN_ON',
  'FAN_OFF',
  'zumbador',
  'buzzer',
  'BUZZER_ON',
  'BUZZER_OFF',
  'tcrt5000',
]);

export const REPLAY_WINDOW_MS = 5000;
const UUID_V4_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

/**
 * Núcleo de validación Supabase (RBAC, AAL2, HW-489/HW-490, Anti-Replay, Auditoría SHA-256)
 * usado para pruebas automatizadas locales y en CI.
 */
export class SupabaseComplianceCore {
  constructor() {
    this.telemetria = new Map();
    this.usedNonces = new Set();
    this.comandos = [];
    this.registrosCruce = [];
    this.auditLogs = [];
    this.lockouts = new Map();
  }

  computeHash(payload) {
    return crypto.createHash('sha256').update(JSON.stringify(payload), 'utf8').digest('hex');
  }

  assertNoOmittedHardware(obj) {
    if (!obj || typeof obj !== 'object') return;
    for (const [k, v] of Object.entries(obj)) {
      if (OMITTED_HARDWARE_KEYS.some((om) => k.toLowerCase().includes(om.toLowerCase()))) {
        throw new Error(`Hardware omitido detectado: ${k}`);
      }
      if (v && typeof v === 'object') this.assertNoOmittedHardware(v);
    }
  }

  publishTelemetry(casetaId, payload, authContext) {
    if (!['DEVICE_IOT', 'ADMIN'].includes(authContext?.role)) {
      throw new Error('Permiso denegado: solo DEVICE_IOT o ADMIN pueden escribir telemetría.');
    }
    this.assertNoOmittedHardware(payload);

    const ir = payload?.sensores?.irBarrera;
    if (!ir || typeof ir.emisorHw489Activo !== 'boolean' || typeof ir.receptorHw490HazRecibido !== 'boolean') {
      throw new Error('Estructura HW-489/HW-490 inválida.');
    }
    const vehiculoEnMedio = ir.emisorHw489Activo && !ir.receptorHw490HazRecibido;
    if (typeof ir.vehiculoEnMedio === 'boolean' && ir.vehiculoEnMedio !== vehiculoEnMedio) {
      throw new Error('Inconsistencia física HW-489/HW-490.');
    }

    if (
      payload.sensores.vibracionSw420 === true &&
      (payload.estadoFsm !== 'ALERTA_CHOQUE' ||
        payload.actuadores.servoSg90Angulo !== 0 ||
        payload.actuadores.semaforoKeyes !== 'ROJO')
    ) {
      throw new Error('Violación fail-safe SW-420.');
    }

    const row = {
      caseta_id: casetaId,
      estado_fsm: payload.estadoFsm,
      emisor_hw489_activo: ir.emisorHw489Activo,
      receptor_hw490_haz_recibido: ir.receptorHw490HazRecibido,
      vehiculo_en_medio: vehiculoEnMedio,
      vibracion_sw420: payload.sensores.vibracionSw420,
      servo_sg90_angulo: payload.actuadores.servoSg90Angulo,
      semaforo_keyes: payload.actuadores.semaforoKeyes,
      timestamp_utc: payload.timestampUtc,
    };
    this.telemetria.set(casetaId, row);
    return row;
  }

  dispatchCommand({ casetaId, command, authContext, nowMs = Date.now() }) {
    const { commandId, tipo, nonce, timestampUtc } = command || {};
    if (OMITTED_HARDWARE_KEYS.some((k) => String(tipo).toUpperCase().includes(k.toUpperCase()))) {
      throw new Error(`Hardware omitido en comando: ${tipo}`);
    }

    if (tipo === 'OPEN_BARRIER') {
      const ok =
        authContext?.role === ROLES.OPERADOR ||
        (authContext?.role === ROLES.ADMIN && authContext?.aal === 'aal2');
      if (!ok) throw new Error('Permisos insuficientes para OPEN_BARRIER.');
    } else if (tipo === 'EMERGENCY_OVERRIDE' || tipo === 'RESET_ALARM') {
      if (!(authContext?.role === ROLES.ADMIN && authContext?.aal === 'aal2')) {
        throw new Error(`${tipo} requiere ADMIN con nivel aal2 (MFA TOTP).`);
      }
    } else {
      throw new Error(`Comando no soportado: ${tipo}`);
    }

    if (!UUID_V4_REGEX.test(commandId || '') || typeof nonce !== 'string' || nonce.length < 16) {
      throw new Error('commandId UUID v4 o nonce inválido.');
    }
    if (Math.abs(nowMs - timestampUtc) > REPLAY_WINDOW_MS) {
      throw new Error('Comando fuera de ventana anti-replay (5s).');
    }
    if (this.usedNonces.has(nonce)) {
      throw new Error('Replay attack detectado: nonce ya consumido.');
    }

    if (tipo === 'OPEN_BARRIER') {
      const tel = this.telemetria.get(casetaId);
      if (!tel || !tel.vehiculo_en_medio) {
        throw new Error('Apertura denegada: sin vehículo en par IR HW-489/HW-490.');
      }
    }

    this.usedNonces.add(nonce);
    const cmdRow = { command_id: commandId, caseta_id: casetaId, tipo, nonce, timestamp_utc: timestampUtc };
    this.comandos.push(cmdRow);

    const log = {
      evento_tipo: `COMANDO_${tipo}`,
      actor_uid: authContext.uid,
      actor_role: authContext.role,
      caseta_id: casetaId,
      resultado: 'PERMITIDO',
      hash_integridad: this.computeHash(cmdRow),
      timestamp_utc: nowMs,
    };
    this.auditLogs.push(log);
    return cmdRow;
  }

  recordVehiclePass({ casetaId, operadorUid, metodoAutorizacion, vehiculoDetectadoIr, timestampUtc = Date.now() }) {
    if (vehiculoDetectadoIr !== true) {
      throw new Error('Vehículo debe estar detectado en IR HW-489/HW-490.');
    }
    const row = {
      cruce_id: crypto.randomUUID(),
      caseta_id: casetaId,
      operador_uid: operadorUid,
      metodo_autorizacion: metodoAutorizacion,
      vehiculo_detectado_ir: true,
      timestamp_utc: timestampUtc,
    };
    row.hash_integridad = this.computeHash(row);
    this.registrosCruce.push(row);
    return row;
  }
}
