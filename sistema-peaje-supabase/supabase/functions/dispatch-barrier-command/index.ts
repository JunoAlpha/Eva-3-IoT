import { createClient } from 'https://esm.sh/@supabase/supabase-js@2';

const UUID_V4_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const OMITTED_KEYS = ['microventilador', 'ventilador', 'fan', 'zumbador', 'buzzer', 'tcrt5000'];
const ALLOWED_COMMANDS = ['OPEN_BARRIER', 'EMERGENCY_OVERRIDE', 'RESET_ALARM'];
const REPLAY_WINDOW_MS = 5000;

async function sha256Hex(input: string): Promise<string> {
  const data = new TextEncoder().encode(input);
  const digest = await crypto.subtle.digest('SHA-256', data);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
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
    return new Response(JSON.stringify({ error: 'Sesión inválida o expirada' }), { status: 401 });
  }

  // Decodificar claim `aal` del JWT (Supabase Auth emite aal1 o aal2 tras TOTP)
  const payloadB64 = jwt.split('.')[1] ?? '';
  const jwtClaims = JSON.parse(atob(payloadB64.replace(/-/g, '+').replace(/_/g, '/')));
  const role = String(userData.user.app_metadata?.role ?? '');
  const aal = String(jwtClaims.aal ?? 'aal1');
  const nowMs = Date.now();

  const body = await req.json();
  const { casetaId, command } = body ?? {};
  const { commandId, tipo, nonce, timestampUtc } = command ?? {};

  const auditLog = async (eventoTipo: string, resultado: string, detalle: Record<string, unknown>) => {
    const hashIntegridad = await sha256Hex(
      JSON.stringify({ eventoTipo, actorUid: userData.user.id, actorRole: role, casetaId, detalle, timestampUtc: nowMs, nonce: nonce ?? null }),
    );
    await adminClient.from('audit_logs').insert({
      evento_tipo: eventoTipo,
      actor_uid: userData.user.id,
      actor_role: role || 'DESCONOCIDO',
      caseta_id: casetaId ?? 'caseta-valdivia-01',
      resultado,
      detalle,
      nonce: nonce ?? null,
      hash_integridad: hashIntegridad,
      timestamp_utc: nowMs,
    });
  };

  if (typeof tipo === 'string' && OMITTED_KEYS.some((k) => tipo.toUpperCase().includes(k.toUpperCase()))) {
    await auditLog('COMANDO_HARDWARE_OMITIDO_RECHAZADO', 'DENEGADO', { tipo });
    return new Response(JSON.stringify({ error: `Hardware omitido en especificación: ${tipo}` }), { status: 400 });
  }

  if (!ALLOWED_COMMANDS.includes(tipo)) {
    return new Response(JSON.stringify({ error: `Comando no soportado: ${tipo}` }), { status: 400 });
  }

  if (tipo === 'OPEN_BARRIER') {
    const allowed = role === 'OPERADOR' || (role === 'ADMIN' && aal === 'aal2');
    if (!allowed) {
      await auditLog('COMANDO_RBAC_DENEGADO', 'DENEGADO', { tipo, aal });
      return new Response(JSON.stringify({ error: 'Permisos insuficientes para abrir barrera' }), { status: 403 });
    }
  } else if (!(role === 'ADMIN' && aal === 'aal2')) {
    await auditLog('COMANDO_AAL2_REQUERIDO_DENEGADO', 'DENEGADO', { tipo, aal });
    return new Response(JSON.stringify({ error: `${tipo} requiere rol ADMIN con MFA TOTP (aal2)` }), { status: 403 });
  }

  if (!UUID_V4_REGEX.test(commandId ?? '') || typeof nonce !== 'string' || nonce.length < 16 || typeof timestampUtc !== 'number') {
    return new Response(JSON.stringify({ error: 'Formato de comando o nonce inválido' }), { status: 400 });
  }

  const driftMs = Math.abs(nowMs - timestampUtc);
  if (driftMs > REPLAY_WINDOW_MS) {
    await auditLog('COMANDO_REPLAY_EXPIRADO', 'DENEGADO', { commandId, tipo, driftMs });
    return new Response(JSON.stringify({ error: 'Comando expirado fuera de ventana anti-replay (5s)' }), { status: 403 });
  }

  // Verificar nonce único
  const { data: existingNonce } = await adminClient.from('used_nonces').select('nonce').eq('nonce', nonce).maybeSingle();
  if (existingNonce) {
    await auditLog('COMANDO_REPLAY_NONCE_REUTILIZADO', 'DENEGADO', { commandId, tipo });
    return new Response(JSON.stringify({ error: 'Replay attack detectado: nonce ya consumido' }), { status: 403 });
  }

  // Para OPEN_BARRIER, exigir vehículo detectado en el par IR HW-489 / HW-490
  if (tipo === 'OPEN_BARRIER') {
    const { data: tel } = await adminClient
      .from('telemetria_caseta')
      .select('emisor_hw489_activo, receptor_hw490_haz_recibido, vehiculo_en_medio')
      .eq('caseta_id', casetaId)
      .maybeSingle();

    if (!tel || !tel.emisor_hw489_activo || tel.receptor_hw490_haz_recibido || !tel.vehiculo_en_medio) {
      await auditLog('COMANDO_SIN_VEHICULO_IR_DENEGADO', 'DENEGADO', { commandId, tipo, tel });
      return new Response(
        JSON.stringify({ error: 'Apertura denegada: no se detecta vehículo entre HW-489 y HW-490' }),
        { status: 409 },
      );
    }
  }

  await adminClient.from('used_nonces').insert({
    nonce,
    command_id: commandId,
    caseta_id: casetaId,
    actor_uid: userData.user.id,
    consumed_at: nowMs,
  });

  await adminClient.from('comandos_caseta').insert({
    command_id: commandId,
    caseta_id: casetaId,
    tipo,
    autor_uid: userData.user.id,
    autor_role: role,
    nonce,
    timestamp_utc: timestampUtc,
  });

  await auditLog(`COMANDO_${tipo}`, 'PERMITIDO', { commandId, tipo });

  return new Response(JSON.stringify({ status: 'DISPATCHED', commandId, tipo }), {
    status: 200,
    headers: { 'Content-Type': 'application/json' },
  });
});
