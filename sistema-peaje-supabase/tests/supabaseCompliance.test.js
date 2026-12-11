import test from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';

import { ROLES, SupabaseComplianceCore } from '../src/services/supabaseComplianceCore.js';

function buildTelemetry(vehicleInMiddle = true) {
  return {
    estadoFsm: vehicleInMiddle ? 'ESPERANDO_PAGO' : 'REPOSO',
    sensores: {
      irBarrera: {
        emisorHw489Activo: true,
        receptorHw490HazRecibido: !vehicleInMiddle,
        vehiculoEnMedio: vehicleInMiddle,
      },
      pulsadorTtp223: false,
      vibracionSw420: false,
      ldrGl5528: 450,
    },
    actuadores: {
      servoSg90Angulo: 0,
      semaforoKeyes: 'ROJO',
      lcd16x2Texto: 'PEAJE VALDIVIA',
    },
    timestampUtc: 1_760_000_000_000,
  };
}

test('Supabase Telemetría: DEVICE_IOT publica HW-489/HW-490 y rechaza hardware omitido', () => {
  const core = new SupabaseComplianceCore();
  const saved = core.publishTelemetry('caseta-01', buildTelemetry(true), { role: ROLES.DEVICE_IOT });
  assert.equal(saved.vehiculo_en_medio, true);

  assert.throws(
    () => core.publishTelemetry('caseta-01', buildTelemetry(true), { role: ROLES.OPERADOR }),
    /Permiso denegado/,
  );

  const badPayload = buildTelemetry(true);
  badPayload.actuadores.zumbador = true;
  assert.throws(
    () => core.publishTelemetry('caseta-01', badPayload, { role: ROLES.DEVICE_IOT }),
    /Hardware omitido/,
  );
});

test('Supabase Comandos: OPEN_BARRIER exige vehículo en IR y ventana anti-replay de 5s', () => {
  const core = new SupabaseComplianceCore();
  const now = 1_760_000_000_000;

  // Sin vehículo en IR => denegado
  core.publishTelemetry('caseta-01', buildTelemetry(false), { role: ROLES.DEVICE_IOT });
  assert.throws(
    () =>
      core.dispatchCommand({
        casetaId: 'caseta-01',
        command: { commandId: crypto.randomUUID(), tipo: 'OPEN_BARRIER', nonce: 'nonce-0123456789abcdef', timestampUtc: now },
        authContext: { uid: 'op-1', role: ROLES.OPERADOR, aal: 'aal1' },
        nowMs: now,
      }),
    /sin vehículo en par IR/,
  );

  // Con vehículo en IR => permitido
  core.publishTelemetry('caseta-01', buildTelemetry(true), { role: ROLES.DEVICE_IOT });
  const ok = core.dispatchCommand({
    casetaId: 'caseta-01',
    command: { commandId: crypto.randomUUID(), tipo: 'OPEN_BARRIER', nonce: 'nonce-ok-0123456789abcd', timestampUtc: now },
    authContext: { uid: 'op-1', role: ROLES.OPERADOR, aal: 'aal1' },
    nowMs: now,
  });
  assert.equal(ok.tipo, 'OPEN_BARRIER');
  assert.equal(core.auditLogs.length, 1);

  // Replay de nonce => denegado
  assert.throws(
    () =>
      core.dispatchCommand({
        casetaId: 'caseta-01',
        command: { commandId: crypto.randomUUID(), tipo: 'OPEN_BARRIER', nonce: 'nonce-ok-0123456789abcd', timestampUtc: now },
        authContext: { uid: 'op-1', role: ROLES.OPERADOR, aal: 'aal1' },
        nowMs: now,
      }),
    /Replay attack detectado/,
  );
});

test('Supabase NIST AAL2 & Auditoría: EMERGENCY_OVERRIDE exige ADMIN aal2 y cruces no tienen cobro real', () => {
  const core = new SupabaseComplianceCore();
  const now = 1_760_000_000_000;

  assert.throws(
    () =>
      core.dispatchCommand({
        casetaId: 'caseta-01',
        command: { commandId: crypto.randomUUID(), tipo: 'EMERGENCY_OVERRIDE', nonce: 'nonce-aal1-0123456789', timestampUtc: now },
        authContext: { uid: 'adm-1', role: ROLES.ADMIN, aal: 'aal1' },
        nowMs: now,
      }),
    /requiere ADMIN con nivel aal2/,
  );

  const ok = core.dispatchCommand({
    casetaId: 'caseta-01',
    command: { commandId: crypto.randomUUID(), tipo: 'EMERGENCY_OVERRIDE', nonce: 'nonce-aal2-0123456789', timestampUtc: now },
    authContext: { uid: 'adm-1', role: ROLES.ADMIN, aal: 'aal2' },
    nowMs: now,
  });
  assert.equal(ok.tipo, 'EMERGENCY_OVERRIDE');

  const pass = core.recordVehiclePass({
    casetaId: 'caseta-01',
    operadorUid: 'op-1',
    metodoAutorizacion: 'PULSADOR_TTP223',
    vehiculoDetectadoIr: true,
    timestampUtc: now,
  });
  assert.match(pass.hash_integridad, /^[0-9a-f]{64}$/);
  assert.equal('monto' in pass, false);
});
