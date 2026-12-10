# 03 · Base de datos (Supabase / Postgres)

> Cada cambio es una migración numerada en `supabase/migrations/` y se documenta aquí.
> Las reglas de negocio (créditos, límites, zona, unicidad) se validan **en la BD**, no solo en la app.

## Cómo aplicar una migración
1. Supabase → **SQL Editor › New query**.
2. Pegar el archivo completo de `supabase/migrations/NNNN_*.sql` → **Run**. Aplicarlas en orden y una sola vez.
3. Pegar el test correspondiente de `supabase/tests/NNNN_*_test.sql` → **Run**. Debe terminar con
   `OK · …`. Corre en una transacción con `ROLLBACK`: no deja datos.

## Tests en local
`.\supabase\tests\run_local.ps1` crea un Postgres temporal (no toca ningún servidor existente), carga
`tests/local/00_supabase_shim.sql` (imitación mínima de Supabase: roles `anon`/`authenticated`,
`auth.users`, `auth.uid()` y sus permisos por defecto), aplica todas las migraciones y corre todos los tests.
Requiere PostgreSQL 18 instalado. El shim **nunca** se corre en Supabase.

## Migraciones

| N.º | Archivo | Contenido | Aplicada en Supabase |
|---|---|---|---|
| 0001 | `0001_nucleo.sql` | `app_config`, `profiles`, celular, roles, RLS, zona de servicio | ✅ 2026-12-10 (test OK en Supabase) |

---

## Tablas

### `app_config`
Valores ajustables sin publicar otra versión de la app. Lectura: todos (`anon`, `authenticated`).
Escritura: solo desde el SQL Editor.

| Columna | Tipo | Notas |
|---|---|---|
| `key` | text PK | `snake_case` |
| `value` | jsonb | número o texto JSON |
| `description` | text | |
| `updated_at` | timestamptz | |

Claves iniciales:

| Clave | Valor | Uso |
|---|---|---|
| `service_zone_center_lat` / `_lng` | -17.78357 / -63.18214 | Plaza 24 de Septiembre (D-007) |
| `service_zone_radius_km` | 9 | Radio de la zona de servicio |
| `search_radius_default_km` / `_min_km` / `_max_km` | 3 / 1 / 15 | Radio de búsqueda del mapa |
| `free_pet_limit` | 2 | Mascotas gratis |
| `free_reminder_limit` | 6 | Recordatorios activos gratis |
| `credit_extra_pets` | 1 | Mascotas por crédito (D-011) |
| `credit_extra_reminders` | 3 | Recordatorios por crédito (D-011) |
| `lost_pet_cost_credits` / `adoption_cost_credits` | 2 / 2 | Costo de publicar |
| `post_expiry_days` | 30 | Vencimiento de publicaciones |
| `report_hide_threshold` | 3 | Reportes para ocultar (D-012) |

### `profiles`
Un perfil por usuario de Supabase Auth. **Se crea solo** al registrarse (trigger `on_auth_user_created`).

| Columna | Tipo | Notas |
|---|---|---|
| `id` | uuid PK | = `auth.users.id`, `ON DELETE CASCADE` |
| `account_type` | enum `account_type` | `usuario` (defecto) \| `negocio` \| `admin` |
| `first_name`, `last_name` | text | 2–50 caracteres, espacios limpiados |
| `phone` | text **UNIQUE** | `CHECK ^\+591[67][0-9]{7}$`, normalizado por trigger |
| `created_at`, `updated_at` | timestamptz | `updated_at` lo mantiene el trigger |

**Permisos y RLS**

| Quién | SELECT | UPDATE | INSERT / DELETE |
|---|---|---|---|
| `anon` | ✗ | ✗ | ✗ |
| `authenticated` | solo su fila | solo su fila y solo `first_name`, `last_name` | ✗ |
| admin (`authenticated` + `is_admin()`) | todas | igual que usuario | ✗ |

Celular y tipo de cuenta no se pueden cambiar desde la app (privilegios por columna). `admin` se asigna a mano:

```sql
update public.profiles set account_type = 'admin' where phone = '+5917XXXXXXX';
```

## Registro (cómo encaja con Supabase Auth — D-004, D-014)
La app llama a `signUp` con:
- `email` = `591XXXXXXXX@phone.patitahub.app` (técnico, derivado del celular normalizado)
- `password` = PIN de 6 dígitos
- `data` (metadata) = `{ first_name, last_name, phone, account_type: "usuario" | "negocio" }`

El trigger `handle_new_user` (en el mismo INSERT de Auth, todo o nada) rechaza el registro si:
el tipo es `admin` u otro, el celular es inválido, el email no corresponde al celular, el nombre no
cumple o el celular ya existe. Si falla, no queda ni usuario de Auth ni perfil.

## Funciones

| Función | Devuelve | Para qué | Ejecutan |
|---|---|---|---|
| `normalize_bo_phone(text)` | text \| null | Normaliza a `+591…`; null si es inválido | todos |
| `phone_auth_email(text)` | text | Email técnico de un celular normalizado | todos |
| `config_numeric(key)` | numeric | Lee `app_config`; error si la clave no existe | todos |
| `is_admin()` | boolean | ¿La sesión es admin? (`SECURITY DEFINER`) | `authenticated` |
| `distance_km(lat1, lng1, lat2, lng2)` | float8 | Distancia haversine en km | todos |
| `in_service_zone(lat, lng)` | boolean | ¿El punto está en la zona de servicio? | todos |
| `handle_new_user()` | trigger | Crea el perfil al registrarse | nadie (trigger) |
| `profiles_before_write()` | trigger | Normaliza nombre/celular, `updated_at` | nadie (trigger) |

La app replica `normalize_bo_phone` y la validación de nombres en `core/validation/` (PhoneNumber,
PersonName) para mostrar errores antes de enviar; la BD es la que decide.

## Tests SQL (`0001_nucleo_test.sql`)
Normalización de celular (válidos e inválidos) · perfil creado y normalizado al registrarse · rechazo de
celular duplicado (aunque se escriba distinto), inválido, registro como admin, email que no corresponde,
nombres fuera de rango o faltantes · UNIQUE de `profiles.phone` por sí solo · RLS: un usuario ve y edita
solo lo suyo, no cambia celular ni tipo, no inserta ni borra · anónimo no ve perfiles · nadie escribe
`app_config` · el admin ve todos · `config_numeric` · distancia y zona de servicio.
