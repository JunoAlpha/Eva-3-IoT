import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const rootDir = path.resolve(__dirname, '..');

test('SQL + RLS: esquema PostgreSQL cumple RBAC, AAL2, inmutabilidad y HW-489/HW-490', () => {
  const sqlPath = path.join(rootDir, 'supabase', 'migrations', '001_init_schema_rls.sql');
  const sql = fs.readFileSync(sqlPath, 'utf8');

  assert.match(sql, /CREATE OR REPLACE FUNCTION public\.is_admin_aal2\(\)/);
  assert.match(sql, /auth\.jwt\(\) ->> 'aal', 'aal1'\) = 'aal2'/);
  assert.match(sql, /ENABLE ROW LEVEL SECURITY/);

  // Columna generada HW-489 + HW-490 y fail-safe SW-420
  assert.match(sql, /vehiculo_en_medio BOOLEAN GENERATED ALWAYS AS \(emisor_hw489_activo AND NOT receptor_hw490_haz_recibido\) STORED/);
  assert.match(sql, /CONSTRAINT chk_failsafe_colision/);

  // Triggers de inmutabilidad (ISO 27001 A.12.4)
  assert.match(sql, /trg_audit_logs_immutable/);
  assert.match(sql, /trg_registros_cruce_immutable/);

  // Sin cobros reales ni hardware omitido en definiciones SQL (ignorando comentarios)
  const sqlWithoutComments = sql.replace(/--.*$/gm, '');
  assert.doesNotMatch(sqlWithoutComments, /monto_clp|microventilador|zumbador|buzzer|tcrt5000/i);
});

test('config.toml: MFA TOTP habilitado para cumplimiento NIST SP 800-63B-4 AAL2', () => {
  const tomlPath = path.join(rootDir, 'supabase', 'config.toml');
  const toml = fs.readFileSync(tomlPath, 'utf8');
  assert.match(toml, /\[auth\.mfa\.totp\]/);
  assert.match(toml, /enroll_enabled = true/);
  assert.match(toml, /verify_enabled = true/);
});
