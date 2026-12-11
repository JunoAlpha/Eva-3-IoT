# Guía de Intervención Manual — Migración a Supabase (Plan Free sin tarjeta)

Esta guía detalla los pasos manuales para desplegar la infraestructura Cloud en **Supabase** cumpliendo **ISO 27001**, **ISO 27400** y **NIST SP 800-63B-4** sin necesidad de ingresar tarjeta de crédito.

---

## Paso 1: Crear el proyecto en Supabase Dashboard
1. Ingresa a [https://supabase.com/dashboard](https://supabase.com/dashboard) e inicia sesión (con GitHub o Google).
2. Haz clic en **New Project** (plan **Free** — $0, sin tarjeta).
3. Elige un nombre (ej. `sistema-peaje-valdivia`), define una contraseña segura para PostgreSQL y selecciona la región más cercana (ej. `South America (São Paulo)`).
4. En **Project Settings > API**, anota:
   - **Project URL** (ej. `https://xxxxxxxxxxxx.supabase.co`)
   - **anon / public key** (para clientes Android/Arduino)
   - **service_role key** (solo para administración puntual; **NUNCA** la pongas en Android, Arduino ni Git).

---

## Paso 2: Aplicar el Esquema SQL, RLS y Triggers
1. En el menú izquierdo de Supabase, entra a **SQL Editor > New query**.
2. Copia y pega todo el contenido de `supabase/migrations/001_init_schema_rls.sql`.
3. Haz clic en **Run**. Esto crea:
   - Tablas `user_profiles`, `telemetria_caseta` (con columna generada `vehiculo_en_medio` de `HW-489`/`HW-490` y constraint fail-safe `SW-420`), `comandos_caseta`, `registros_cruce` (sin cobros reales), `audit_logs` (con triggers append-only inmutables), `used_nonces` y `auth_lockouts`.
   - Políticas **RLS** de mínimo privilegio y verificación **AAL2** (`auth.jwt() ->> 'aal' = 'aal2'`).
   - Suscripción **Realtime** para `telemetria_caseta`.

---

## Paso 3: Habilitar Autenticación y MFA TOTP Nativo (NIST SP 800-63B-4 AAL2)
1. En **Authentication > Providers**, deja habilitado **Email** (y **Google** si usarás federación).
2. En **Authentication > Multi-Factor Authentication (MFA)**, asegúrate de que **TOTP (App Authenticator)** esté **Enabled**.
3. En **Authentication > Users**, crea las 3 identidades (no requieren correo real):
   - `operador@peaje.cl` (persona en caseta)
   - `admin@peaje.cl` (supervisor remoto con MFA TOTP)
   - `caseta01@peaje.cl` (placa Arduino UNO R4 WiFi)
4. Asigna el rol en `app_metadata` de cada usuario ejecutando en **SQL Editor** (reemplazando los emails si usaste otros):
   ```sql
   UPDATE auth.users
   SET raw_app_meta_data = raw_app_meta_data || '{"role":"OPERADOR"}'::jsonb
   WHERE email = 'operador@peaje.cl';

   UPDATE auth.users
   SET raw_app_meta_data = raw_app_meta_data || '{"role":"ADMIN"}'::jsonb
   WHERE email = 'admin@peaje.cl';

   UPDATE auth.users
   SET raw_app_meta_data = raw_app_meta_data || '{"role":"DEVICE_IOT"}'::jsonb
   WHERE email = 'caseta01@peaje.cl';
   ```

---

## Paso 4: Desplegar las Edge Functions con Supabase CLI
Desde PowerShell en `c:\Users\juann\OneDrive\Desktop\IoT Ev2\eva2-IoT\sistema-peaje-supabase`:

```powershell
npx supabase login
npx supabase link --project-ref TU_PROJECT_REF
npx supabase functions deploy dispatch-barrier-command
npx supabase functions deploy publish-telemetry
```
*(Nota: `SUPABASE_URL` y `SUPABASE_SERVICE_ROLE_KEY` ya vienen inyectadas automáticamente en Supabase Edge Functions sin configuración extra).*

---

## Paso 5: Conectar Android y Arduino UNO R4 WiFi
1. **App Android**: En `eva2-IoT`, cuando quieras usar la nube real de Supabase (en lugar del modo simulado), llama al iniciar la app:
   ```kotlin
   SupabaseRuntimeConfig.configureSupabase(
       url = "https://TU_PROJECT_REF.supabase.co",
       anonKey = "TU_ANON_KEY",
       tokenProvider = { SupabaseAuth.getInstance().getCurrentIdToken() }
   )
   ```
2. **Arduino UNO R4 WiFi (ESP32-S3)**: Carga el certificado raíz CA de Supabase/Cloudflare para TLS 1.3 (puerto 443) y realiza `POST` a:
   `https://TU_PROJECT_REF.supabase.co/functions/v1/publish-telemetry`
   con el header `Authorization: Bearer <JWT_DE_DEVICE_IOT>` y `apikey: <TU_ANON_KEY>`.
