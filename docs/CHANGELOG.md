# Changelog

## 2026-12-22 · Versión 1.3: Opciones (D-039)
- Engranaje arriba a la derecha y botón en Cuenta: foto de perfil, tema (Blanco, Negro, Sistema) y color principal
  (azul, turquesa, verde, lila, rosa, naranja).
- El tema oscuro pasa a fondos casi negros.
- Migración `0010_foto_perfil.sql` aplicada y con test en verde; tipo `profile` en el Worker de fotos.
- Página web: sección nueva de personalización y captura principal actualizada.
- `wrangler deploy` dentro de `worker/` tomaba la configuración de la web: ahora se indica `--config`.

## 2026-12-22 · Versión 1.2: modo oscuro y logo arriba (D-038)
- Logo y nombre de PatitaHub arriba de todas las pestañas, debajo de la barra de estado.
- Modo oscuro en toda la app, incluidos el mapa y la pantalla de arranque; se elige en Cuenta › Apariencia.
- Datos de prueba nuevos cargados en Supabase: 8 negocios gratis, 6 Pro con 49 productos, 2 pendientes, 1 rechazado,
  8 mascotas perdidas, 6 en adopción y 3 avistamientos, con 78 fotos en R2.

## 2026-12-18 · Precios en créditos (D-037)
- Mascota perdida pasa a 3 créditos (adopción sigue en 2); recarga mínima de 10 créditos; 1 crédito = Bs 1.
- Los negocios verificados activan o renuevan el plan Pro desde Mi negocio por 50 créditos cada 30 días
  (`buy_business_pro`); ven su saldo e historial en Cuenta.
- Panel admin: no deja sumar menos de 10 créditos.
- Migración `0009_precios_creditos.sql` aplicada en Supabase; su test y los de 0003–0008 en verde contra la base real.
- Versión 1.1 publicada en la página web, con los precios nuevos.

## 2026-12-16 · Salida a producción
- Panel admin rediseñado (D-036): portada "Resumen" con lo que hay que revisar, totales y últimos
  créditos; secciones en la barra inferior con avisos; tarjetas con acciones según el estado.
- Migración `0008_admin_resumen.sql` (`admin_dashboard`), aplicada y con test en verde.
- APK de producción firmado con clave propia y optimizado: 3,4 MB (antes 27) (D-035). Al probarlo
  aparecieron y se corrigieron dos fallas que el APK de prueba no tenía: se cerraba al abrir
  (WorkManager) y las fotos salían en blanco (Coil).
- Página web de descarga en Cloudflare (`web/`): https://patitahub.patitahub-media-worker.workers.dev
- Datos de prueba borrados de la base (25 cuentas → solo el admin) y las 50 fotos de R2, con copia previa de
  la base (`supabase/mantenimiento/`).

## 2026-12-10 · Identidad visual (D-034)
- Íconos propios (carpeta `Assets/`) en la barra inferior, los filtros del mapa y las pantallas; relleno
  cuando están seleccionados.
- Paleta celeste, blanco y celeste medio; la app queda siempre en modo claro.
- Mapa: cada punto muestra su ícono (veterinaria, tienda, perdida, adopción) en vez del pin genérico;
  también en el mapa de avistamientos.
- Logo de huella: ícono de la app, bienvenida, arranque y pantalla de carga.

## 2026-12-10 · Datos de prueba, panel admin y mapa
- Datos de prueba cargados en Supabase (D-032): 5 veterinarias y tiendas gratis, 4 Pro con stock y fotos
  (Hospital Veterinario Santa Cruz, VetCare 24 Horas, Clínica Mascotas Felices, Mundo Animal), una
  pendiente y una rechazada, 6 mascotas perdidas, 5 en adopción, 2 avistamientos y cuentas con créditos.
- Migración `0007_admin_usuarios.sql` (`admin_list_users`), aplicada y con test en verde.
- Panel admin (D-033): pestaña Usuarios con todas las cuentas, buscador, filtro por tipo y carga de
  créditos; Negocios lista todos con buscador, contadores, orden (pendientes primero) e insignias.
- Mapa: los negocios Pro tienen pin más grande con su color; al tocar un negocio se abre una vista previa
  (los Pro con logo, horario, descripción y stock con fotos y precios).

## 2026-12-10 · Fase 11
- Tests de UI (Compose) de los flujos críticos: registro (validación y datos normalizados), login (PIN
  corto no envía), publicar perdida (foto obligatoria, cobro de 2 créditos) y sin créditos no deja
  publicar. Fakes compartidos en `app/src/sharedTest` (D-031). Espresso 3.7.0 y androidx-test-junit 1.3.0
  (la 3.5.1 no anda en Android 16).
- Panel admin: los negocios ocultos por moderación muestran "Oculto" y el botón "Volver a mostrar"
  (antes, si ya no quedaban reportes pendientes, no había forma de mostrarlos desde la app).
- APK de prueba: `dist/PatitaHub-1.0-prueba.apk` (debug, fuera de Git). 275 tests unitarios + 4 de UI.

## 2026-12-10 · Fases 9 y 10 cerradas
- 0005 y 0006 aplicadas en Supabase; sus tests SQL pasan también en la base remota (con
  `supabase/apply_remote.ps1 -Test`, D-030). El test de `next_due_at` ahora corre como dueño.
- Probado en el emulador: alta de mascotas, recordatorio mensual, "Hecho" (avanza al mes siguiente y queda
  en el historial), permiso de notificaciones, límite de 2 mascotas y ampliación con 1 crédito; reportar un
  negocio (validación, agradecimiento, "ya lo habías reportado"), bandeja del admin, restaurar y ocultar
  (el negocio sale del mapa).
- Arreglos de la prueba: las filas de motivos del diálogo de reporte miden 48 dp (era fácil tocar la de al
  lado); a un negocio no se le ofrece "ya se resolvió"; el dueño de un negocio oculto ve el aviso "Oculto
  por reportes" en Mi negocio.

## 2026-12-10 · Fase 10
- Migración `0006_reportes.sql`: `reports` (un reporte pendiente por usuario y contenido), ocultado
  automático con 3 reportes de usuarios distintos (D-012), bandeja del admin y resolución (restaurar u
  ocultar, D-029). Los negocios suman `hidden` y dejan de verse en el mapa, la ficha y el stock si se
  ocultan. Tests SQL en verde en local.
- App: botón "Reportar" (motivo y detalle opcional) en la ficha de publicaciones ajenas vigentes, en los
  avistamientos que ve la dueña y en la ficha de negocios; pestaña Reportes en el panel admin con
  restaurar u ocultar (con confirmación). 273 tests unitarios.

## 2026-12-10 · Fase 9
- Migración `0005_mascotas.sql`: `pets`, `reminders` (solo activos) y `reminder_log` (historial). Límite
  gratis de 2 mascotas y 6 recordatorios activos controlado por triggers en la BD; `buy_extension` cobra 1
  crédito y suma +1 mascota o +3 recordatorios para siempre (D-011, D-028). Marcar hecho pasa al historial
  y, si se repite, avanza a la próxima fecha futura. Tests SQL en verde en local.
- App: pestaña Mis mascotas (uso del plan, próximos recordatorios con "Hecho", lista de mascotas, agregar
  o ampliar con 1 crédito), alta y edición de mascota con foto, ficha con recordatorios e historial, y alta
  y edición de recordatorios (tipo, fecha y hora, repetición). Error nuevo "llegaste al límite".
- Notificaciones locales con WorkManager: se programan al iniciar sesión y tras cada cambio, se borran al
  cerrar sesión. Nueva dependencia `androidx.work:work-runtime-ktx` y permiso `POST_NOTIFICATIONS`.
- Pantallas hechas con dos subagentes en paralelo (según CLAUDE.md) y revisadas. 261 tests unitarios.

## 2026-12-10 · Fase 8
- Migración `0004_publicaciones.sql`: `posts` (perdidas y adopción en una tabla, D-027) y `sightings`.
  Publicar cobra 2 créditos en la misma función (sin saldo no queda nada), foto obligatoria del propio
  usuario, todo dentro de la zona; las cuentas de negocio no publican. Vencen a los 30 días sin tareas
  programadas (`expires_at`). La ficha da el contacto del dueño solo si está vigente; la dueña ve los
  avistamientos con el contacto de quien avisó y la marca encontrada / adoptada. Tests SQL en verde en local.
- App: pestaña Encuentra (Perdidas, En adopción y Mías; botón Publicar), publicar con foto, especie,
  fecha y hora, ubicación en el mapa y costo/saldo, ficha con contacto por WhatsApp / llamada y "La vi",
  avisar un avistamiento, y en la ficha propia el mapa y la lista de avistamientos.
- El mapa muestra perdidas y adopciones vigentes; tocar una abre su ficha.
- Pantallas hechas con dos subagentes en paralelo (según CLAUDE.md) y revisadas. 215 tests unitarios.
- 0004 aplicada en Supabase. Probado en el emulador con la cuenta admin: publicar una perdida con foto
  (saldo 3 → 1), verla en Perdidas, Mías y el mapa, abrir la ficha desde el pin y marcarla encontrada
  (sale del mapa). Arreglado: el mapa no recargaba los puntos al volver, así que una publicación nueva
  no aparecía hasta reabrir la app. Falta probar a mano un avistamiento desde otra cuenta (cubierto por
  los tests SQL).

## 2026-12-10 · Fase 7
- Migración `0003_creditos.sql`: saldo en `profiles.credits` (nunca negativo) e historial en
  `credit_transactions`. Nadie los escribe desde la API: `grant_credits` y `spend_credits` son internas;
  el cobro es todo o nada y se deshace si falla la operación que lo usa (D-026). El admin busca una cuenta
  por celular y suma o quita de 1 a 100 créditos. Tests SQL nuevos, en verde en local.
- App: tarjeta de saldo en Cuenta (no en cuentas negocio), pantalla de historial y pestaña Créditos en
  el panel admin (buscar por celular, sumar o quitar con confirmación). Error nuevo de "créditos
  insuficientes" para las fases 8 y 9.
- Pantallas hechas con un subagente (según CLAUDE.md) y revisadas. 156 tests unitarios.
- 0003 aplicada en Supabase. Probado en el emulador con la cuenta admin: saldo en Cuenta, búsqueda por
  celular con espacios, sumar 5 y quitar 2 con confirmación, historial con motivo, nota, fecha y saldo.

## 2026-12-10 · Fase 6
- Migración `0002_negocios.sql`: `businesses` (uno por cuenta de negocio, en la zona de servicio, pendiente
  hasta que el admin lo verifica) y `products` (stock, solo Pro). Funciones públicas que solo muestran
  negocios verificados y ocultan datos Pro sin Pro vigente (D-023); funciones de admin para verificar,
  rechazar con motivo y activar o quitar el Pro. Mover o renombrar un negocio lo vuelve a revisión (D-024);
  datos Pro y stock solo con Pro vigente (D-025). Tests SQL nuevos, todos en verde en local.
- App: Mi negocio (estado y Pro), registrar/editar con selector de ubicación en el mapa, personalización
  Pro (teléfono, descripción, horario, color, redes, logo y portada), Stock (agregar, editar, borrar,
  disponible/agotado), ficha pública (cómo llegar; con Pro: llamar, WhatsApp, redes y stock) y panel admin
  de negocios (verificar, rechazar, Pro de 1 a 12 meses, quitar Pro, llamar al dueño y ver ubicación).
- El mapa muestra los negocios verificados; tocar uno abre su ficha.
- Pantallas de la Fase 6 hechas con dos subagentes (según CLAUDE.md) y revisadas. 136 tests unitarios.
- 0002 aplicada en Supabase. Probado en el emulador: el negocio verificado aparece en el mapa y abre su ficha.
  Corregido: en la ficha sin color Pro, el texto de la cabecera y del botón era blanco sobre naranja claro
  (ilegible en modo oscuro); ahora usa el color de texto del tema.

## 2026-12-10 · Fase 5
- Mapa OpenStreetMap con osmdroid (D-021): círculo de búsqueda de 1–15 km (por defecto 3, se recuerda),
  zona de servicio punteada, punto azul del usuario y atribución de OSM.
- Ubicación con el `LocationManager` del sistema (sin Google Play). Sin permiso o fuera de la zona,
  el mapa se centra en la Plaza 24 de Septiembre y lo avisa.
- Capas Negocios / Perdidas / Adopción y filtro Veterinarias / Tiendas. Los puntos llegan con las
  fases 6 y 8 (D-022). Zona y radios leídos de `app_config`.
- 71 tests unitarios (Geo, MapConfig, MapViewModel). Probado en el emulador: permiso denegado,
  permitido, radio máximo y ubicación fuera de la zona.

## 2026-12-10 · Fase 4
- Worker `worker/` (JS sin dependencias, D-020): subir (con sesión de Supabase), servir y borrar fotos
  en R2; valida tipo real por bytes y tamaño; claves `<tipo>/<usuario>/<uuid>`. 13 tests con `node --test`.
- App: `ImageCompressor` (rotación EXIF, 1600 px, JPEG, sin GPS), `MediaRepository` contra el Worker,
  Coil 3.4 para mostrar imágenes (3.5+ exige compileSdk 37.1). URL del Worker en `local.properties`.
- Pantalla de diagnóstico de fotos (solo debug) en Cuenta. 52 tests unitarios. Docs: `05_FOTOS.md`, D-019, D-020.
- Worker desplegado en Cloudflare con sus secretos; subida, lectura y borrado verificados en producción
  desde el emulador. Fase 4 cerrada.

## 2026-12-10 · Fase 3
- `AuthRepository` con Supabase Auth: registro (email técnico + PIN, metadata para el perfil), login,
  cierre de sesión (aunque no haya internet) y lectura del perfil. Sesión persistente (supabase-kt).
- La navegación raíz sigue el estado de la sesión (D-017): carga, error de perfil con reintentar,
  bienvenida o Home según corresponda. Se quitaron los accesos de "modo desarrollo".
- Pantallas de registro (usuario/negocio, nombre, apellido, celular, PIN + confirmación) y login,
  con validación y mensajes de error de Supabase en español.
- PIN: 6 dígitos y sin PIN triviales (D-018). Cuenta muestra el perfil real y permite cerrar sesión.
- 42 tests unitarios (PIN, errores de auth, ViewModels de registro, login y cuenta).
- Probado por el usuario en el emulador: registro, login, validaciones, sesión persistente, celular
  duplicado y panel de admin tras asignar el rol por SQL. Fase 3 cerrada.
- Limpieza de avisos de lint (colores sin usar, etiqueta redundante).

## 2026-12-10 · Fase 2
- Migración `0001_nucleo.sql`: `app_config` con todos los valores configurables, `profiles` con tipo de
  cuenta, celular normalizado y único, nombres 2–50; perfil creado por trigger al registrarse (D-014);
  RLS y privilegios por columna; `is_admin()`; zona de servicio con haversine (D-015).
- Tests SQL `0001_nucleo_test.sql` (ejecutables en el SQL Editor) y runner local `run_local.ps1` (D-016).
- App: `PhoneNumber` y `PersonName` en `core/validation/`, con la misma lógica que la BD. 24 tests unitarios.
- Documentación de la base: `03_BASE_DE_DATOS.md`.
- Migración `0001` aplicada en Supabase; `0001_nucleo_test.sql` pasa en el SQL Editor. Fase 2 cerrada.
- Test SQL ajustado para Supabase (`auth.users.id` sin default, sin `session_replication_role`).

## 2026-12-10 · Fase 1
- Dependencias: Hilt + KSP, Navigation Compose tipada, supabase-kt (Auth, Postgrest) con Ktor OkHttp,
  kotlinx-serialization, íconos M3, MockK, Turbine y coroutines-test. Kotlin 2.4.21, Java 17 (D-013).
- Claves de Supabase expuestas vía `BuildConfig` desde `local.properties`; permiso de Internet.
- Tema M3 PatitaHub (claro/oscuro, sin color dinámico).
- Navegación: Bienvenida, Registro y Login (placeholders), Home con barra inferior según tipo de cuenta,
  panel Admin (placeholder). Accesos de "modo desarrollo" solo en debug. Rutas en `04_RUTAS.md`.
- Cuenta muestra el tipo de cuenta y el estado del cliente Supabase.
- 17 tests unitarios: `AccountType`, `SupabaseConfig`, pestañas por cuenta, `AccountViewModel`.
- Probado en el emulador: bienvenida → Home (admin) → Cuenta, sin errores.

## 2026-12-10 · Fase 0
- Fase 0 completada: proyecto Android creado (Compose, minSdk 26), repo en GitHub, Supabase y R2 configurados.
- Documentación inicial: especificación MVP, guía de setup, decisiones (D-001 a D-009), roadmap, CLAUDE.md.
- Confirmados los puntos pendientes: D-004 aceptada (PIN de 6 dígitos), zona de ~9 km (D-007) y nuevas
  D-010 (foto obligatoria en adopción), D-011 (ampliación por créditos), D-012 (ocultado con 3 reportes).
