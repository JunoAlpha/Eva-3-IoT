-- ============================================================================
-- Esquema PostgreSQL + Row Level Security (RLS) — Sistema de Peaje Autónomo
-- Cumplimiento: ISO/IEC 27001:2022, ISO/IEC 27400:2022, NIST SP 800-63B-4
-- Hardware: Par IR HW-489 (Emisor) + HW-490 (Receptor), SW-420, LDR GL5528,
--           TTP223, Servo SG90, Semáforo Keyes, LCD 16x2 I2C.
-- Omitidos: Microventilador DC 5V y Zumbador piezoeléctrico.
-- Operación: Sin cobros monetarios reales; apertura solo con vehículo en IR.
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ----------------------------------------------------------------------------
-- 1. Funciones auxiliares RBAC y NIST SP 800-63B-4 (AAL2)
-- ----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.current_app_role()
RETURNS TEXT
LANGUAGE sql
STABLE
AS $$
  SELECT COALESCE(auth.jwt() -> 'app_metadata' ->> 'role', '');
$$;

CREATE OR REPLACE FUNCTION public.is_aal2()
RETURNS BOOLEAN
LANGUAGE sql
STABLE
AS $$
  SELECT COALESCE(auth.jwt() ->> 'aal', 'aal1') = 'aal2';
$$;

CREATE OR REPLACE FUNCTION public.is_operator_or_admin()
RETURNS BOOLEAN
LANGUAGE sql
STABLE
AS $$
  SELECT public.current_app_role() IN ('OPERADOR', 'ADMIN');
$$;

CREATE OR REPLACE FUNCTION public.is_admin_aal2()
RETURNS BOOLEAN
LANGUAGE sql
STABLE
AS $$
  SELECT public.current_app_role() = 'ADMIN' AND public.is_aal2();
$$;

-- ----------------------------------------------------------------------------
-- 2. Tabla de perfiles de usuario (RBAC)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.user_profiles (
  id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE RESTRICT,
  full_name TEXT NOT NULL,
  email TEXT NOT NULL UNIQUE,
  role TEXT NOT NULL CHECK (role IN ('OPERADOR', 'ADMIN', 'DEVICE_IOT')),
  mfa_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.user_profiles ENABLE ROW LEVEL SECURITY;

CREATE POLICY "user_profiles_select_self_or_admin"
  ON public.user_profiles FOR SELECT
  USING (auth.uid() = id OR public.is_admin_aal2());

CREATE POLICY "user_profiles_admin_aal2_insert"
  ON public.user_profiles FOR INSERT
  WITH CHECK (public.is_admin_aal2());

CREATE POLICY "user_profiles_admin_aal2_update"
  ON public.user_profiles FOR UPDATE
  USING (public.is_admin_aal2())
  WITH CHECK (public.is_admin_aal2());

-- ----------------------------------------------------------------------------
-- 3. Telemetría en tiempo real (Supabase Realtime sobre PostgreSQL)
--    Reemplaza a Firebase Realtime Database
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.telemetria_caseta (
  caseta_id TEXT PRIMARY KEY,
  estado_fsm TEXT NOT NULL CHECK (estado_fsm IN ('REPOSO', 'ESPERANDO_PAGO', 'PASO_AUTORIZADO', 'ALERTA_CHOQUE')),
  emisor_hw489_activo BOOLEAN NOT NULL,
  receptor_hw490_haz_recibido BOOLEAN NOT NULL,
  vehiculo_en_medio BOOLEAN GENERATED ALWAYS AS (emisor_hw489_activo AND NOT receptor_hw490_haz_recibido) STORED,
  pulsador_ttp223 BOOLEAN NOT NULL DEFAULT FALSE,
  vibracion_sw420 BOOLEAN NOT NULL DEFAULT FALSE,
  ldr_gl5528 INTEGER NOT NULL CHECK (ldr_gl5528 BETWEEN 0 AND 1023),
  servo_sg90_angulo INTEGER NOT NULL CHECK (servo_sg90_angulo BETWEEN 0 AND 90),
  semaforo_keyes TEXT NOT NULL CHECK (semaforo_keyes IN ('ROJO', 'AMARILLO', 'VERDE')),
  lcd_16x2_texto TEXT NOT NULL CHECK (char_length(lcd_16x2_texto) <= 32),
  timestamp_utc BIGINT NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  -- Protocolo fail-safe ante colisión SW-420 (ISO 27400 Cl. 7.2)
  CONSTRAINT chk_failsafe_colision CHECK (
    NOT vibracion_sw420 OR (estado_fsm = 'ALERTA_CHOQUE' AND servo_sg90_angulo = 0 AND semaforo_keyes = 'ROJO')
  )
);

ALTER TABLE public.telemetria_caseta ENABLE ROW LEVEL SECURITY;

CREATE POLICY "telemetria_read_operator_or_admin"
  ON public.telemetria_caseta FOR SELECT
  USING (public.is_operator_or_admin() OR public.current_app_role() = 'DEVICE_IOT');

CREATE POLICY "telemetria_write_device_or_admin_aal2"
  ON public.telemetria_caseta FOR INSERT
  WITH CHECK (public.current_app_role() = 'DEVICE_IOT' OR public.is_admin_aal2());

CREATE POLICY "telemetria_update_device_or_admin_aal2"
  ON public.telemetria_caseta FOR UPDATE
  USING (public.current_app_role() = 'DEVICE_IOT' OR public.is_admin_aal2())
  WITH CHECK (public.current_app_role() = 'DEVICE_IOT' OR public.is_admin_aal2());

-- ----------------------------------------------------------------------------
-- 4. Comandos remotos hacia caseta (Anti-replay + RBAC + IR-gated)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.comandos_caseta (
  command_id UUID PRIMARY KEY,
  caseta_id TEXT NOT NULL REFERENCES public.telemetria_caseta(caseta_id),
  tipo TEXT NOT NULL CHECK (tipo IN ('OPEN_BARRIER', 'EMERGENCY_OVERRIDE', 'RESET_ALARM')),
  autor_uid UUID NOT NULL REFERENCES auth.users(id),
  autor_role TEXT NOT NULL,
  nonce TEXT NOT NULL UNIQUE CHECK (char_length(nonce) >= 16),
  timestamp_utc BIGINT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.comandos_caseta ENABLE ROW LEVEL SECURITY;

CREATE POLICY "comandos_read_authorized"
  ON public.comandos_caseta FOR SELECT
  USING (public.is_operator_or_admin() OR public.current_app_role() = 'DEVICE_IOT');

-- Ningún cliente inserta directamente sin pasar por Edge Function (service_role) o validación estricta
CREATE POLICY "comandos_deny_direct_update_delete"
  ON public.comandos_caseta FOR UPDATE
  USING (FALSE);

-- ----------------------------------------------------------------------------
-- 5. Registros de cruce vehicular (Sin cobros monetarios reales)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.registros_cruce (
  cruce_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  caseta_id TEXT NOT NULL,
  operador_uid UUID NOT NULL REFERENCES auth.users(id),
  metodo_autorizacion TEXT NOT NULL CHECK (metodo_autorizacion IN ('PULSADOR_TTP223', 'REMOTO_OPERADOR', 'OVERRIDE_ADMIN')),
  vehiculo_detectado_ir BOOLEAN NOT NULL CHECK (vehiculo_detectado_ir = TRUE),
  hash_integridad TEXT NOT NULL CHECK (char_length(hash_integridad) = 64),
  timestamp_utc BIGINT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.registros_cruce ENABLE ROW LEVEL SECURITY;

CREATE POLICY "registros_cruce_read_operator_or_admin"
  ON public.registros_cruce FOR SELECT
  USING (public.is_operator_or_admin());

CREATE POLICY "registros_cruce_insert_operator_or_admin"
  ON public.registros_cruce FOR INSERT
  WITH CHECK (public.is_operator_or_admin() AND operador_uid = auth.uid() AND vehiculo_detectado_ir = TRUE);

-- ----------------------------------------------------------------------------
-- 6. Bitácora Forense Inmutable (ISO 27001 A.12.4 / ISO 27400 Cl. 12.1)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.audit_logs (
  log_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  evento_tipo TEXT NOT NULL,
  actor_uid TEXT NOT NULL,
  actor_role TEXT NOT NULL,
  caseta_id TEXT NOT NULL,
  resultado TEXT NOT NULL CHECK (resultado IN ('PERMITIDO', 'DENEGADO', 'ALERTA')),
  detalle JSONB NOT NULL DEFAULT '{}'::jsonb,
  nonce TEXT,
  hash_integridad TEXT NOT NULL CHECK (char_length(hash_integridad) = 64),
  timestamp_utc BIGINT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.audit_logs ENABLE ROW LEVEL SECURITY;

-- Solo Administradores con MFA AAL2 pueden leer la bitácora forense
CREATE POLICY "audit_logs_read_admin_aal2"
  ON public.audit_logs FOR SELECT
  USING (public.is_admin_aal2());

-- Bloqueo absoluto de UPDATE y DELETE en registros_cruce y audit_logs a nivel de trigger SQL
CREATE OR REPLACE FUNCTION public.prevent_mutation_append_only()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
  RAISE EXCEPTION 'Operación prohibida: tabla inmutable (ISO 27001 A.12.4).';
END;
$$;

DROP TRIGGER IF EXISTS trg_audit_logs_immutable ON public.audit_logs;
CREATE TRIGGER trg_audit_logs_immutable
  BEFORE UPDATE OR DELETE ON public.audit_logs
  FOR EACH ROW EXECUTE FUNCTION public.prevent_mutation_append_only();

DROP TRIGGER IF EXISTS trg_registros_cruce_immutable ON public.registros_cruce;
CREATE TRIGGER trg_registros_cruce_immutable
  BEFORE UPDATE OR DELETE ON public.registros_cruce
  FOR EACH ROW EXECUTE FUNCTION public.prevent_mutation_append_only();

-- ----------------------------------------------------------------------------
-- 7. Tablas internas de seguridad (Nonces anti-replay y Lockouts fuerza bruta)
--    Sin políticas públicas: solo accesibles desde Edge Functions (service_role)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.used_nonces (
  nonce TEXT PRIMARY KEY,
  command_id UUID NOT NULL,
  caseta_id TEXT NOT NULL,
  actor_uid TEXT NOT NULL,
  consumed_at BIGINT NOT NULL
);

ALTER TABLE public.used_nonces ENABLE ROW LEVEL SECURITY;

CREATE TABLE IF NOT EXISTS public.auth_lockouts (
  uid TEXT PRIMARY KEY,
  failed_attempts INTEGER NOT NULL DEFAULT 0,
  lockout_until BIGINT NOT NULL DEFAULT 0,
  updated_at BIGINT NOT NULL
);

ALTER TABLE public.auth_lockouts ENABLE ROW LEVEL SECURITY;

-- Habilitar Supabase Realtime para la tabla de telemetría
ALTER PUBLICATION supabase_realtime ADD TABLE public.telemetria_caseta;
