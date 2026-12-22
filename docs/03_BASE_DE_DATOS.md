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
| 0002 | `0002_negocios.sql` | `businesses`, `products`, verificación, Pro, funciones públicas y de admin | ✅ aplicada (2026-12-10) |
| 0003 | `0003_creditos.sql` | `profiles.credits`, `credit_transactions`, cobro en la BD, asignación por el admin | ✅ aplicada (2026-12-10) |
| 0004 | `0004_publicaciones.sql` | `posts` (perdidas y adopción), `sightings`, publicar con cobro, vencimiento, avistamientos | ✅ aplicada (2026-12-10) |
| 0005 | `0005_mascotas.sql` | `pets`, `reminders`, `reminder_log`, límites gratis y ampliación con créditos | ✅ aplicada (2026-12-10) |
| 0006 | `0006_reportes.sql` | `reports`, ocultado automático con 3 reportes, bandeja y resolución del admin, `businesses.hidden` | ✅ aplicada (2026-12-10) |
| 0007 | `0007_admin_usuarios.sql` | `admin_list_users`: lista y buscador de cuentas del panel admin | ✅ aplicada (2026-12-10) |
| 0008 | `0008_admin_resumen.sql` | `admin_dashboard`: totales y pendientes de la portada del panel admin | ✅ aplicada (2026-12-16) |
| 0009 | `0009_precios_creditos.sql` | Precios en créditos y `buy_business_pro` (D-037) | ✅ aplicada (2026-12-18) |
| 0010 | `0010_foto_perfil.sql` | `profiles.photo_key`: foto de perfil (D-039) | ✅ aplicada (2026-12-22) |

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
| `lost_pet_cost_credits` / `adoption_cost_credits` | 3 / 2 | Costo de publicar (perdida 3 desde 0009, D-037) |
| `pro_cost_credits` / `pro_period_days` | 50 / 30 | Precio del plan Pro: 50 créditos por 30 días (0009, D-037) |
| `credit_min_topup` | 10 | Recarga mínima que carga el admin (0009, D-037) |
| `admin_credit_adjust_max` | 100 | Máximo que el admin suma o quita por movimiento (0003) |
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
| `credits` | integer | Saldo (0003). `CHECK >= 0`, empieza en 0. La API no lo puede escribir: solo `grant_credits` / `spend_credits` (D-026) |
| `extra_pets`, `extra_reminders` | integer | Cupos comprados con créditos (0005, D-011). `CHECK >= 0`; solo los cambia `buy_extension` |
| `photo_key` | text | Foto de perfil (0010, D-039): clave `profile/…` del propio usuario; no para `negocio` |
| `created_at`, `updated_at` | timestamptz | `updated_at` lo mantiene el trigger |

**Permisos y RLS**

| Quién | SELECT | UPDATE | INSERT / DELETE |
|---|---|---|---|
| `anon` | ✗ | ✗ | ✗ |
| `authenticated` | solo su fila | solo su fila y solo `first_name`, `last_name`, `photo_key` | ✗ |
| admin (`authenticated` + `is_admin()`) | todas | igual que usuario | ✗ |

Celular y tipo de cuenta no se pueden cambiar desde la app (privilegios por columna). `admin` se asigna a mano:

```sql
update public.profiles set account_type = 'admin' where phone = '+5917XXXXXXX';
```

### `businesses` (0002)
Un negocio por cuenta de tipo `negocio` (`owner_id` UNIQUE). Solo aparece en el mapa cuando el admin lo
verifica.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | uuid PK | |
| `owner_id` | uuid UNIQUE → `profiles` | `ON DELETE CASCADE` |
| `name` | text | 2–80, espacios limpiados |
| `type` | enum `business_type` | `veterinaria` \| `tienda` |
| `lat`, `lng` | float8 | **dentro de la zona de servicio** (trigger) |
| `status` | enum `business_status` | `pendiente` (siempre al crear) \| `verificado` \| `rechazado` |
| `rejection_reason` | text | obligatorio si `rechazado`, ≤200 |
| `verified_at` | timestamptz | |
| `pro_until` | timestamptz | Pro vigente si es futuro (`pro_active()`) |
| `contact_phone` | text | Pro · normalizado a `+591…` |
| `description`, `opening_hours` | text | Pro · ≤500 y ≤200 |
| `accent_color` | text | Pro · `naranja`, `verde`, `azul`, `violeta`, `rosa`, `rojo`, `turquesa`, `marron` |
| `facebook_url`, `instagram_url` | text | Pro · solo enlaces `https://` de facebook.com e instagram.com |
| `logo_key`, `cover_key` | text | Pro · clave del Worker (D-019) **del propio dueño** |
| `created_at`, `updated_at` | timestamptz | |

Reglas del trigger `businesses_before_write`: solo cuentas `negocio` crean negocios; todo negocio nuevo
queda `pendiente` y sin Pro; cambiar nombre, tipo o ubicación de un negocio verificado o rechazado lo
vuelve a `pendiente` (D-024); los datos Pro solo se cargan o cambian con el Pro vigente (quitarlos siempre
se puede, D-025).

**Permisos y RLS**

| Quién | SELECT directo | INSERT | UPDATE | DELETE |
|---|---|---|---|---|
| `anon` | ✗ | ✗ | ✗ | ✗ |
| dueño | su negocio | `owner_id, name, type, lat, lng` | nombre, tipo, ubicación y campos Pro | el suyo |
| admin | todos | — | solo con las funciones `admin_*` | — |
| otros usuarios | ✗ (leen por `businesses_near` y `business_public`, D-023) | ✗ | ✗ | ✗ |

`status`, `rejection_reason`, `verified_at` y `pro_until` no tienen permiso de escritura desde la API:
solo cambian con `admin_review_business` y `admin_set_business_pro`.

### `products` (0002)
Stock de un negocio. Crear y editar exige Pro vigente (trigger); borrar siempre se puede.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | uuid PK | |
| `business_id` | uuid → `businesses` | `ON DELETE CASCADE`, no se puede cambiar |
| `name` | text | 2–80 |
| `brand` | text | opcional, ≤60 |
| `price_bs` | numeric(10,2) | 0–100 000 |
| `photo_key` | text | opcional, clave `product/…` del dueño |
| `available` | boolean | disponible o agotado |
| `created_at`, `updated_at` | timestamptz | |

RLS: el dueño ve, crea, edita y borra los de su negocio (`owns_business()`); el admin ve todos; el resto lee
solo por `business_products_public`.

### `credit_transactions` (0003)
Historial de créditos (spec 5.5). Una fila por movimiento.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | bigint identity PK | |
| `user_id` | uuid → `profiles` | `ON DELETE CASCADE` |
| `amount` | integer | ≠ 0: positivo suma, negativo gasta |
| `balance_after` | integer | saldo después del movimiento, ≥ 0 |
| `reason` | enum `credit_reason` | `asignacion_admin`, `ajuste_admin`, `mascota_perdida`, `adopcion`, `ampliacion_mascotas`, `ampliacion_recordatorios`, `plan_pro` (0009) |
| `reference_id` | uuid | publicación o mascota relacionada (fases 8 y 9) |
| `note` | text | ≤200 |
| `created_by` | uuid → `profiles` | quién lo hizo (el admin); `ON DELETE SET NULL` |
| `created_at` | timestamptz | |

RLS: cada uno ve los suyos; el admin ve todos. Nadie escribe desde la API (sin INSERT/UPDATE/DELETE):
solo `grant_credits` y `spend_credits`.

### `posts` (0004)
Mascotas perdidas y en adopción (spec 5.3). Solo se crean con `create_post`, que cobra los créditos en la
misma transacción (D-026). Las cuentas de negocio no publican.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | uuid PK | |
| `owner_id` | uuid → `profiles` | `ON DELETE CASCADE` |
| `kind` | enum `post_kind` | `perdida` \| `adopcion`; no cambia |
| `species` | enum `species` | `perro` \| `gato` \| `otro` |
| `pet_name` | text | 1–40; **obligatorio en perdida**, opcional en adopción |
| `description` | text | ≤500, opcional |
| `photo_key` | text | **obligatoria**: clave `lost/…` o `adoption/…` del propio dueño (D-010, D-019) |
| `lat`, `lng` | float8 | **dentro de la zona de servicio** |
| `lost_at` | timestamptz | perdida: obligatoria, no futura; adopción: null |
| `reason` | text | adopción: obligatorio (3–300); perdida: null |
| `approx_age` | text | adopción, opcional (≤30) |
| `status` | enum `post_status` | `activa` \| `resuelta` (encontrada / adoptada) \| `oculta` (Fase 10) |
| `resolved_at` | timestamptz | obligatorio si `resuelta` |
| `expires_at` | timestamptz | `created_at` + `post_expiry_days` (30); no cambia. **Vencida** = activa con `expires_at` pasado (D-027) |
| `created_at`, `updated_at` | timestamptz | |

RLS: el dueño ve las suyas (todas) y el admin ve todas. Nadie escribe directo: crear, cerrar y avistar
van por funciones. Los demás leen por `posts_near` y `post_public`, que solo devuelven las **vigentes**.

### `sightings` (0004)
Avistamientos de una mascota perdida (gratis, cualquier usuario con sesión, también negocios).

| Columna | Tipo | Notas |
|---|---|---|
| `id` | uuid PK | |
| `post_id` | uuid → `posts` | solo perdidas **vigentes** (hint `publicacion_cerrada` si no) |
| `author_id` | uuid → `profiles` | |
| `photo_key` | text | **obligatoria**, clave `sighting/…` del autor |
| `lat`, `lng` | float8 | dentro de la zona |
| `seen_at` | timestamptz | no futura ni anterior a la pérdida |
| `comment` | text | ≤300, opcional |
| `hidden` | boolean | moderación (Fase 10) |
| `created_at` | timestamptz | |

RLS: el autor ve los suyos y el admin todos; el dueño de la publicación los ve (con el contacto de quien
avisó) por `post_sightings`.

### `pets` (0005)
Fichas de mascota (spec 5.4). Límite: `free_pet_limit` (2) + `profiles.extra_pets` (D-011, D-028).
Las cuentas de negocio no tienen mascotas.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | uuid PK | |
| `owner_id` | uuid → `profiles` | lo pone el trigger (`auth.uid()`); no cambia |
| `name` | text | 1–40, obligatorio |
| `species` | enum `species` | `perro` \| `gato` \| `otro` |
| `breed` | text | ≤40, opcional |
| `sex` | enum `pet_sex` | `macho` \| `hembra` \| `desconocido` (defecto) |
| `birth_date` | date | aproximada, opcional, no futura |
| `photo_key` | text | opcional, clave `pet/…` del propio dueño |
| `notes` | text | ≤500, opcional |
| `created_at`, `updated_at` | timestamptz | |

RLS: cada dueño ve, crea, edita y borra las suyas (privilegios por columna: no elige dueño). El trigger
bloquea el perfil al crear para que dos altas a la vez no pasen el límite (hint `limite_mascotas`).
Borrar una mascota borra sus recordatorios e historial.

### `reminders` (0005)
Recordatorios **activos** (spec 5.4). Límite: `free_reminder_limit` (6) + `profiles.extra_reminders`.

| Columna | Tipo | Notas |
|---|---|---|
| `id` | uuid PK | |
| `pet_id` | uuid → `pets` | de una mascota propia; `ON DELETE CASCADE` |
| `owner_id` | uuid → `profiles` | sale de la mascota (trigger) |
| `kind` | enum `reminder_kind` | `vacuna` \| `desparasitacion` \| `bano` \| `consulta` \| `medicamento` \| `otro` |
| `title` | text | ≤60, opcional |
| `due_at` | timestamptz | fecha y hora |
| `repeat` | enum `reminder_repeat` | `ninguna` \| `semanal` \| `mensual` \| `anual` |
| `notes` | text | ≤300, opcional |
| `created_at`, `updated_at` | timestamptz | |

RLS: cada dueño ve, crea, edita y borra los suyos; no puede colgar uno de una mascota ajena ni moverlo
a una (hint `limite_recordatorios` al pasar el límite). Marcar hecho va por `complete_reminder`.

### `reminder_log` (0005)
Historial de recordatorios hechos. Solo lo escribe `complete_reminder`; cada dueño ve el suyo.
Columnas: `id`, `reminder_id` (→ `reminders`, `SET NULL`), `pet_id`, `owner_id`, `kind`, `title`,
`due_at`, `done_at`.

### `reports` (0006)
Reportes de contenido (spec 5.6). Solo se crean con `report_content`; los resuelve el admin (D-029).

| Columna | Tipo | Notas |
|---|---|---|
| `id` | bigint PK | |
| `target_type` | enum `report_target` | `publicacion` \| `avistamiento` \| `negocio` |
| `target_id` | uuid | id del contenido |
| `reporter_id` | uuid → `profiles` | quien reporta (no puede ser el dueño del contenido) |
| `reason` | enum `report_reason` | `falso` \| `inapropiado` \| `spam` \| `ya_resuelto` \| `otro` |
| `detail` | text | ≤300, opcional |
| `created_at` | timestamptz | |
| `resolved_at`, `resolved_by`, `resolution` | | al resolver: `restaurado` \| `oculto` |

Índice único parcial: un reporte **pendiente** por usuario y contenido (D-012). RLS: cada uno ve los
suyos; el admin, todos. Con `report_hide_threshold` (3) pendientes de usuarios distintos, el contenido
se oculta solo: publicación → `status = 'oculta'`, avistamiento → `hidden`, negocio → `businesses.hidden`
(columna nueva; las funciones públicas de 0002 se redefinen para excluirlos).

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
| `pro_active(ts)` | boolean | ¿Pro vigente? | todos |
| `media_key_owner(key, tipo)` | uuid \| null | Dueño de una clave de foto del Worker | todos |
| `clean_text(text)` | text \| null | Recorta y convierte "" en null | todos |
| `owns_business(id)` | boolean | ¿El negocio es de la sesión? (`SECURITY DEFINER`) | `authenticated` |
| `businesses_near(lat, lng, radio_km)` | tabla | Negocios **verificados** en el radio (recortado a 1–15 km); logo y color solo con Pro | `authenticated` |
| `business_public(id)` | fila | Ficha de un negocio verificado; campos Pro en null sin Pro vigente | `authenticated` |
| `business_products_public(id)` | tabla | Stock de un negocio verificado con Pro vigente | `authenticated` |
| `admin_review_business(id, estado, motivo)` | fila | Verificar o rechazar (rechazar exige motivo) | admin |
| `admin_set_business_pro(id, hasta)` | fila | Activar Pro hasta una fecha futura, o quitarlo con null | admin |
| `businesses_before_write()`, `products_before_write()` | trigger | Limpieza, zona, Pro y re-verificación | nadie (trigger) |
| `grant_credits(usuario, cantidad, motivo, nota, por)` | int | Suma créditos y deja el movimiento; devuelve el saldo | nadie (solo otras funciones) |
| `spend_credits(usuario, cantidad, motivo, referencia, nota, por)` | int | **Cobra** todo o nada; sin saldo falla con hint `creditos_insuficientes`. La usan las funciones que publican (fases 8 y 9) dentro de su transacción | nadie (solo otras funciones) |
| `admin_find_user(celular)` | fila | Busca una cuenta por celular (normaliza) con su saldo | admin |
| `admin_adjust_credits(usuario, cantidad, nota)` | int | Suma (+) de 10 a 100 créditos (recarga mínima, hint `recarga_minima`, 0009) o quita (−) de 1 a 100; no deja saldo negativo | admin |
| `buy_business_pro()` | timestamptz | El dueño de un negocio **verificado** compra Pro: **cobra 50 créditos** y suma 30 días al vencimiento (desde hoy si ya venció). Sin verificar: 42501 con hint `negocio_no_verificado` (0009, D-037) | `authenticated` (dueño) |
| `admin_list_users(texto, límite)` | filas | Todas las cuentas (más nuevas primero, hasta 500) con saldo, negocio y su estado, mascotas y publicaciones activas; busca por nombre, nombre del negocio o dígitos del celular (0007). `admin_find_user` queda sin uso en la app | admin |
| `admin_dashboard()` | json | Cuentas, negocios (pendientes, verificados, Pro y Pro que vencen en 7 días), publicaciones activas, mascotas, reportes pendientes, créditos sin usar y los últimos 5 movimientos (0008) | admin |
| `post_is_live(estado, vence)` | boolean | ¿Activa y sin vencer? | todos |
| `create_post(tipo, especie, foto, lat, lng, nombre, descripción, perdida_el, motivo, edad)` | fila | Publica y **cobra** (perdida 3, adopción 2; `app_config`); sin saldo no queda nada | `authenticated` (no negocios) |
| `resolve_post(id)` | fila | El dueño la marca encontrada / adoptada (también si venció) | dueño |
| `create_sighting(publicación, foto, lat, lng, visto_el, comentario)` | fila | Avisar que se vio una perdida vigente | `authenticated` |
| `posts_near(lat, lng, radio_km, tipo)` | tabla | Publicaciones **vigentes** en el radio (1–15 km), más nuevas primero | `authenticated` |
| `post_public(id)` | fila | Ficha con nombre y celular del dueño; cerradas o vencidas solo para el dueño y el admin. `status` incluye `vencida` | `authenticated` |
| `post_sightings(id)` | tabla | Avistamientos: el dueño y el admin ven todos con el contacto de quien avisó; los demás, solo los suyos | `authenticated` |
| `posts_before_write()`, `sightings_before_write()` | trigger | Limpieza, zona, foto propia, fechas, vencimiento y campos fijos | nadie (trigger) |
| `pet_limit(usuario)`, `reminder_limit(usuario)` | int | Límite gratis + cupos comprados | nadie (internas) |
| `my_limits()` | fila | Uso y límite de mascotas y recordatorios, cupos por crédito y saldo | `authenticated` |
| `buy_extension(tipo)` | int | `mascotas` (+1) o `recordatorios` (+3): **cobra 1 crédito** y amplía para siempre; devuelve el límite nuevo | `authenticated` (no negocios) |
| `complete_reminder(id)` | fila \| nada | Marca hecho: pasa al historial; si se repite avanza a la próxima fecha futura, si no deja de estar activo | dueño |
| `next_due_at(fecha, repetición)` | timestamptz | Próximo paso de la repetición que quede en el futuro | nadie (interna) |
| `pets_before_write()`, `reminders_before_write()` | trigger | Dueño, límites, foto propia, fechas y campos fijos | nadie (trigger) |
| `report_content(tipo, id, motivo, detalle)` | boolean | Reporta contenido visible y ajeno; false si ya lo había reportado. Con 3 pendientes de usuarios distintos lo oculta | `authenticated` |
| `admin_reports()` | tabla | Contenido con reportes pendientes: título, foto, dueño, oculto, cantidad, motivos y detalles | admin |
| `admin_resolve_reports(tipo, id, ocultar)` | int | Restaura u oculta y cierra los reportes pendientes | admin |
| `report_target_owner`, `report_target_visible`, `set_report_target_hidden` | | Auxiliares de reportes | nadie (internas) |

La app replica `normalize_bo_phone` y la validación de nombres en `core/validation/` (PhoneNumber,
PersonName) para mostrar errores antes de enviar; la BD es la que decide.

## Tests SQL (`0001_nucleo_test.sql`)
Normalización de celular (válidos e inválidos) · perfil creado y normalizado al registrarse · rechazo de
celular duplicado (aunque se escriba distinto), inválido, registro como admin, email que no corresponde,
nombres fuera de rango o faltantes · UNIQUE de `profiles.phone` por sí solo · RLS: un usuario ve y edita
solo lo suyo, no cambia celular ni tipo, no inserta ni borra · anónimo no ve perfiles · nadie escribe
`app_config` · el admin ve todos · `config_numeric` · distancia y zona de servicio.

## Tests SQL (`0002_negocios_test.sql`)
Un negocio nuevo queda pendiente y sin Pro aunque se intente otra cosa · un solo negocio por cuenta · no
puede elegir estado ni Pro · datos Pro y stock rechazados sin Pro · el negocio no llama funciones de admin ·
fuera de zona rechazado · no crea a nombre de otro · una cuenta `usuario` no puede tener negocio · los
pendientes no salen en el mapa ni en la tabla · el admin rechaza (motivo obligatorio), verifica y activa Pro
(no con fecha pasada) · con Pro: teléfono normalizado, paleta, enlaces y fotos propias validados, precio
negativo rechazado · un negocio no toca el stock de otro · un usuario ve el negocio verificado en el mapa
(radio recortado a 1–15 km), la ficha Pro y su stock, pero no las tablas · mover el negocio lo vuelve a
pendiente y lo saca del mapa · sin Pro se ocultan datos Pro y stock, no se cargan ni editan, pero sí se
quitan datos y se borran productos · anónimo no accede a nada.

## Tests SQL (`0003_creditos_test.sql`)
Saldo inicial 0 · el usuario no cambia su saldo, no escribe el historial ni llama a `grant_credits`,
`spend_credits` o las funciones de admin · el admin busca por celular (con espacios o +591; inválido
rechazado; sin cuenta → 0 filas), suma y quita (no deja negativo, rechaza 0, más de 100 y usuarios
inexistentes) y ve el historial ajeno · el historial guarda monto, saldo, motivo, nota limpia y quién lo
hizo; cada usuario ve solo el suyo · cobro: deja la referencia, sin saldo falla con
`creditos_insuficientes` sin cambiar nada, saldo exacto llega a 0, y si la operación que cobra falla
después el cobro se deshace · anónimo no accede.

## Tests SQL (`0004_publicaciones_test.sql`)
Sin créditos no se publica y no queda nada a medias · publicar una perdida cobra 2 (movimiento con la
referencia), vence a los 30 días y limpia textos · fallan sin cobrar: foto ajena o de otro tipo, fuera de
zona, fecha futura, perdida sin nombre o sin fecha, adopción sin motivo · con 1 crédito ya no alcanza ·
nadie inserta ni actualiza directo · una cuenta de negocio no publica · otro usuario ve las vigentes
(filtro por tipo y radio) y la ficha con el contacto, no lee la tabla, avista (no adopciones, no con foto
ajena, no futuro, no fuera de zona) y no cierra publicaciones ajenas · un tercero no ve avistamientos
ajenos · la dueña ve el contacto de quien avistó y la marca encontrada (dos veces falla) · cerrada: sale
del mapa, nadie más la ve y no se avista · vencida: sale del mapa, la dueña la ve "vencida" y la puede
cerrar · el admin ve todo · anónimo no accede.

## Tests SQL (`0005_mascotas_test.sql`)
Crear mascota limpia textos y pone el dueño · foto ajena o de otro tipo y nacimiento futuro rechazados ·
la tercera mascota falla con `limite_mascotas` · `my_limits` · el usuario no edita sus cupos ni elige
dueño · ampliar sin créditos falla sin dar cupo; con créditos suma +1 mascota y +3 recordatorios, deja
el movimiento y rechaza tipos inválidos sin cobrar · el décimo recordatorio (con 9 de límite) falla con
`limite_recordatorios` · hecho de una vez: sale de activos, queda en el historial y libera lugar · semanal
atrasado avanza al próximo paso futuro · otro usuario no ve ni toca mascotas, recordatorios ni historial
ajenos, no cuelga recordatorios de mascotas ajenas ni completa los ajenos · no se mueve un recordatorio a
una mascota ajena · una cuenta de negocio no crea mascotas ni amplía · borrar la mascota borra sus
recordatorios y su historial.

## Tests SQL (`0006_reportes_test.sql`)
No se reporta lo propio ni lo inexistente; nadie inserta reportes directo; un usuario no ve la bandeja
ni resuelve · el mismo usuario no suma dos veces (devuelve false) · con 2 reportes sigue visible, con 3
de usuarios distintos la publicación se oculta (sale del mapa y de la ficha) y ya no se puede reportar;
la dueña la ve `oculta` · bandeja del admin: lo oculto y más reportado primero, con título, contacto,
motivos y detalles · restaurar vuelve a mostrar y cierra los reportes; después se puede reportar de
nuevo · ocultar definitivo un avistamiento · negocio oculto: sale del mapa, la ficha y el stock, y el
dueño no puede des-ocultarlo · anónimo no reporta.

## Tests SQL (`0007_admin_usuarios_test.sql`)
Un usuario común no lista cuentas (42501) · el admin ve todas, las más nuevas primero, con saldo,
negocio, mascotas y publicaciones activas · busca por nombre sin importar mayúsculas, por nombre del
negocio y por dígitos del celular (con o sin 591) · el límite se respeta.

## Tests SQL (`0008_admin_resumen_test.sql`)
Un usuario común no ve el resumen (42501) · los totales y pendientes cambian con los datos · trae como
máximo 5 movimientos de créditos.

## Tests SQL (`0009_precios_creditos_test.sql`)
Precios nuevos en `app_config` · el admin no puede cargar menos de 10 (quitar sí) · sin negocio no se
compra Pro · un negocio pendiente no compra ni se le cobra · el verificado compra (−50, motivo
`plan_pro`, 30 días), renovar suma 30 días al vencimiento vigente, sin saldo no cobra ni cambia la fecha ·
con el Pro vencido cuenta desde hoy · anon no puede. Los tests 0003–0006 fijan los precios viejos dentro de
su transacción para seguir probando lo suyo.

## Mantenimiento (`supabase/mantenimiento/`, D-035)
- `backup.sql`: devuelve todas las tablas y cuentas en un JSON. Guardarlo en `backups/` (fuera de Git:
  tiene datos personales).
- `limpieza_produccion.sql`: borra los datos anteriores a la salida a producción y conserva la cuenta
  admin y `app_config`. Es irreversible: probar antes con `-DryRun`.

## Datos de prueba (`supabase/seed/`, D-032)
`build_seed.mjs` genera `seed_demo.sql` (29 cuentas, 17 negocios, 49 productos, 14
publicaciones, 3 avistamientos y créditos) y la lista de fotos a subir; `make_images.mjs` dibuja las fotos (PNG) sin dependencias.
Se carga con `supabase/run_sql.ps1 supabase/seed/seed_demo.sql` (con `-DryRun` termina en ROLLBACK) y se
borra con `seed_demo_clean.sql`. Todo lo de prueba usa ids `de000000-…` y celulares `+591 6000 00xx` (inventados).
