import { createClient } from 'https://esm.sh/@supabase/supabase-js@2';

const OMITTED_KEYS = ['microventilador', 'ventilador', 'fan', 'zumbador', 'buzzer', 'tcrt5000'];
const FSM_STATES = ['REPOSO', 'ESPERANDO_PAGO', 'PASO_AUTORIZADO', 'ALERTA_CHOQUE'];
const SEMAFORO_STATES = ['ROJO', 'AMARILLO', 'VERDE'];

function hasOmittedHardware(obj: unknown): string | null {
  if (!obj || typeof obj !== 'object') return null;
  for (const [k, v] of Object.entries(obj as Record<string, unknown>)) {
    if (OMITTED_KEYS.some((om) => k.toLowerCase().includes(om))) return k;
    const nested = hasOmittedHardware(v);
    if (nested) return nested;
  }
  return null;
}

Deno.serve(async (req: Request) => {
  if (req.method !== 'POST') {
    return new Response(JSON.stringify({ error: 'Método no permitido' }), { status: 405 });
  }

  const supabaseUrl = Deno.env.get('SUPABASE_URL') ?? '';
  const serviceKey = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY') ?? '';
  const authHeader = req.headers.get('Authorization') ?? '';

  if (!authHeader.startsWith('Bearer ')) {
    return new Response(JSON.stringify({ error: 'Token Bearer requerido' }), { status: 401 });
  }

  const adminClient = createClient(supabaseUrl, serviceKey);
  const jwt = authHeader.replace('Bearer ', '').trim();
  const { data: userData, error: userErr } = await adminClient.auth.getUser(jwt);
  if (userErr || !userData.user) {
    return new Response(JSON.stringify({ error: 'Token inválido' }), { status: 401 });
  }

  const role = String(userData.user.app_metadata?.role ?? '');
  if (!['DEVICE_IOT', 'ADMIN'].includes(role)) {
    return new Response(JSON.stringify({ error: 'Solo DEVICE_IOT o ADMIN pueden publicar telemetría' }), { status: 403 });
  }

  const body = await req.json();
  const omittedKey = hasOmittedHardware(body);
  if (omittedKey) {
    return new Response(JSON.stringify({ error: `Hardware omitido detectado: ${omittedKey}` }), { status: 400 });
  }

  const { casetaId, estadoFsm, sensores, actuadores, timestampUtc } = body ?? {};
  const ir = sensores?.irBarrera;

  if (
    !casetaId ||
    !FSM_STATES.includes(estadoFsm) ||
    typeof ir?.emisorHw489Activo !== 'boolean' ||
    typeof ir?.receptorHw490HazRecibido !== 'boolean' ||
    !SEMAFORO_STATES.includes(actuadores?.semaforoKeyes) ||
    typeof timestampUtc !== 'number'
  ) {
    return new Response(JSON.stringify({ error: 'Payload de telemetría inválido' }), { status: 400 });
  }

  const expectedVehicle = ir.emisorHw489Activo && !ir.receptorHw490HazRecibido;
  if (typeof ir.vehiculoEnMedio === 'boolean' && ir.vehiculoEnMedio !== expectedVehicle) {
    return new Response(JSON.stringify({ error: 'Inconsistencia física HW-489/HW-490' }), { status: 400 });
  }

  if (sensores.vibracionSw420 === true && (estadoFsm !== 'ALERTA_CHOQUE' || actuadores.servoSg90Angulo !== 0 || actuadores.semaforoKeyes !== 'ROJO')) {
    return new Response(JSON.stringify({ error: 'Violación fail-safe ante impacto SW-420' }), { status: 400 });
  }

  const { error: upsertErr } = await adminClient.from('telemetria_caseta').upsert({
    caseta_id: casetaId,
    estado_fsm: estadoFsm,
    emisor_hw489_activo: ir.emisorHw489Activo,
    receptor_hw490_haz_recibido: ir.receptorHw490HazRecibido,
    pulsador_ttp223: Boolean(sensores.pulsadorTtp223),
    vibracion_sw420: Boolean(sensores.vibracionSw420),
    ldr_gl5528: Number(sensores.ldrGl5528),
    servo_sg90_angulo: Number(actuadores.servoSg90Angulo),
    semaforo_keyes: actuadores.semaforoKeyes,
    lcd_16x2_texto: String(actuadores.lcd16x2Texto ?? ''),
    timestamp_utc: timestampUtc,
    updated_at: new Date().toISOString(),
  });

  if (upsertErr) {
    return new Response(JSON.stringify({ error: upsertErr.message }), { status: 400 });
  }

  return new Response(JSON.stringify({ status: 'OK', vehiculoEnMedio: expectedVehicle }), {
    status: 200,
    headers: { 'Content-Type': 'application/json' },
  });
});
