# Registro de decisiones (ADR)

> Cada decisión importante: qué se decidió, por qué y qué alternativas se descartaron.
> Formato: `D-NNN · Título — fecha — estado`.

### D-001 · Kotlin + Jetpack Compose + Material 3 — 2026-12-10 — aceptada
Es el stack oficial y recomendado por Google para Android nativo; M3 viene integrado en Compose.
Descartado: Flutter / React Native (el requisito es Android Studio y nativo), XML Views (más lento de desarrollar).

### D-002 · Supabase como backend — 2026-12-10 — aceptada
Postgres con RLS, Auth y PostGIS (búsquedas por distancia) en un solo servicio, con librería oficial para Kotlin.

### D-003 · OpenStreetMap para el mapa — 2026-12-10 — aceptada
Gratis y sin API key ni cuenta de facturación. Google Maps queda como mejora futura.

### D-004 · Login con celular + PIN de 6 dígitos, sin SMS — 2026-12-10 — aceptada (confirmada por el usuario)
El pedido original era "registrar con número y listo". Sin ningún secreto, cualquiera que escriba el
número de otra persona entraría a su cuenta (créditos, mascotas, publicaciones). El PIN no cuesta nada
y lo evita. Implementación: Supabase Auth email+contraseña, con un email técnico interno
`591XXXXXXXX@phone.patitahub.app` (el usuario nunca lo ve) y el PIN como contraseña.
La unicidad del número se garantiza dos veces: email único en Auth + `UNIQUE` en `profiles.phone`.
Migración futura: activar Phone Auth de Supabase con un proveedor de SMS.

### D-005 · Créditos y plan Pro asignados por admin — 2026-12-10 — aceptada
Sin pasarela de pago en el MVP. Historial de movimientos + funciones RPC que cobran de forma atómica.

### D-006 · Fotos vía Cloudflare Worker con binding a R2 — 2026-12-10 — aceptada
El Worker recibe la subida, valida la sesión de Supabase (`/auth/v1/user`), limita tipo y tamaño, guarda
en R2 y sirve las imágenes. Así **no hay claves de R2 en la app** ni bucket público.
Descartado: URLs prefirmadas S3 (requieren manejar claves S3) y bucket público `r2.dev` (con límite de uso y sin control).

### D-007 · Zona de servicio como círculo configurable — 2026-12-10 — aceptada
Aproximación del 8.º anillo con ~9 km desde la Plaza 24 de Septiembre, guardada en `app_config`.
Radio de ~9 km confirmado por el usuario el 2026-12-10.
Se puede reemplazar por un polígono exacto sin cambiar la app.

### D-008 · Panel admin dentro de la app — 2026-12-10 — aceptada
Pantallas visibles solo para el rol `admin`. Más rápido que un panel web para el MVP.

### D-009 · Contacto solo por WhatsApp / llamada — 2026-12-10 — aceptada
Un chat interno duplicaría el trabajo. El número de quien publica solo se usa en los botones de contacto
y solo lo ven usuarios registrados.

### D-010 · Foto obligatoria en adopción — 2026-12-10 — aceptada
Igual que en mascotas perdidas y avistamientos: una publicación sin foto casi no genera contactos y
facilita publicaciones falsas. Se valida en la BD (columna `NOT NULL`) y en la app.

### D-011 · Ampliación del panel: 1 crédito = +1 mascota o +3 recordatorios — 2026-12-10 — aceptada
Ampliaciones permanentes sobre el límite gratis (2 mascotas / 6 recordatorios activos). Los valores
viven en `app_config` para ajustarlos sin publicar otra versión de la app. El cobro y el control del
límite ocurren en la BD.

### D-012 · Ocultado automático con 3 reportes distintos — 2026-12-10 — aceptada
Al llegar a 3 reportes de usuarios distintos, el contenido pasa a `oculta` hasta que un admin lo revise
(restaurar u ocultar definitivamente). Umbral configurable en `app_config`; cada usuario cuenta una sola
vez por contenido (`UNIQUE` en BD).

### D-013 · Base técnica de la app (Fase 1) — 2026-12-10 — aceptada
- **Versiones**: Kotlin 2.4.21 (la que usa supabase-kt 3.9.0; con 2.2 no compila contra sus metadatos),
  AGP 9.5 con Kotlin integrado (sin plugin `kotlin-android`), KSP 2.3.15, Hilt 2.61, Navigation 2.10,
  Java 17. Todo centralizado en `gradle/libs.versions.toml`.
- **Navegación tipada** (`@Serializable`) en vez de rutas como texto: errores en compilación, no en ejecución.
  Un `NavHost` raíz (auth / Home / Admin) y otro anidado para las pestañas de la barra inferior.
- **Supabase**: cliente único por Hilt (`SupabaseModule`) con Auth + Postgrest y motor Ktor OkHttp.
  URL y clave publicable entran por `BuildConfig` desde `local.properties`.
- **Tema**: paleta propia (naranja / verde azulado / mostaza), claro y oscuro. El color dinámico de
  Android 12+ queda **apagado** para conservar la identidad de marca.
- **Estructura**: módulo único por features — `core/` (config, di, model), `navigation/`, `ui/` (tema y
  componentes) y `feature/<nombre>/`.

### D-014 · Perfil creado por trigger y atado al celular — 2026-12-10 — aceptada
El perfil se crea con un trigger sobre `auth.users` en el mismo INSERT del registro: si el perfil es
inválido (celular, nombre, tipo) el registro entero falla, y nunca quedan usuarios de Auth sin perfil.
Además el trigger exige que el email técnico corresponda al celular, así el UNIQUE de Auth y el de
`profiles.phone` protegen lo mismo. Celular y tipo de cuenta no son editables desde la app
(privilegios por columna); `admin` solo se asigna con SQL.
Descartado: crear el perfil con un segundo llamado desde la app (puede fallar a medias).

### D-015 · Zona de servicio con haversine en SQL, sin PostGIS por ahora — 2026-12-10 — aceptada
Para saber si un punto está dentro de un círculo alcanza con la fórmula de haversine, que funciona en
cualquier Postgres y se prueba en local. PostGIS se activa en la Fase 5, cuando haga falta buscar por
radio con índices espaciales.

### D-016 · Tests SQL ejecutables en Supabase y en local — 2026-12-10 — aceptada
Los tests son SQL plano con `ASSERT` dentro de una transacción con `ROLLBACK`: se pegan en el SQL Editor
sin instalar nada (pgTAP no hace falta). En local, `run_local.ps1` levanta un Postgres temporal con una
imitación mínima de Supabase (roles, `auth.users`, `auth.uid()`). Descartado por ahora: Supabase CLI +
Docker (descarga pesada; se puede sumar más adelante).

### D-017 · La sesión decide la navegación — 2026-12-10 — aceptada
Un único `AuthRepository` traduce el `sessionStatus` de supabase-kt a `AuthState`
(`Loading` / `SignedOut` / `SignedIn(perfil)` / `ProfileError`) y la raíz de la UI reacciona a ese estado.
Registro, login y "cerrar sesión" no navegan por su cuenta. Así no hay forma de quedar en Home sin
sesión (p. ej. si la sesión vence) ni de volver con "atrás" al login. La sesión la guarda y renueva
supabase-kt en el teléfono.

### D-018 · PIN: 6 dígitos y sin PIN triviales; sin recuperación en el MVP — 2026-12-10 — aceptada
Al registrarse se rechazan PIN con todos los dígitos iguales o en escalera (000000, 123456, 987654…).
Riesgo conocido: un PIN de 6 dígitos solo resiste por el límite de intentos de Supabase Auth
(Authentication › Rate Limits). No hay "olvidé mi PIN" sin SMS: en el MVP el admin puede asignar un
PIN nuevo desde el panel de Supabase (Authentication › Users). Con SMS (fuera del MVP) se agrega la recuperación.

### D-019 · Fotos: lectura pública por clave no adivinable; la BD guarda la clave — 2026-12-10 — aceptada
Subir y borrar exige sesión de Supabase (validada por el Worker en `/auth/v1/user`); leer no, porque
la clave lleva un UUID aleatorio imposible de adivinar. Así las fotos se cachean un año en el teléfono
y en Cloudflare, y Coil las carga sin headers especiales. Las fotos de mascotas y productos no son datos
sensibles; los datos de contacto siguen protegidos por RLS. En la BD se guarda la clave
(`pet/<usuario>/<uuid>.jpg`), no la URL: se puede cambiar el dominio del Worker sin migrar datos.
La app re-comprime a JPEG de 1600 px, lo que además elimina la ubicación GPS de la foto.
Descartado: URLs firmadas con vencimiento (más complejidad, rompen la caché, sin beneficio real aquí).

### D-020 · Worker en JavaScript sin dependencias — 2026-12-10 — aceptada
El Worker es un solo archivo JS que usa solo APIs web estándar; los tests corren con `node --test`
sin `npm install`. Menos piezas que mantener que TypeScript + bundler + Vitest para ~150 líneas.

### D-021 · Mapa con osmdroid + tiles de OpenStreetMap; ubicación sin Google Play — 2026-12-10 — aceptada
osmdroid 6.1.20 dentro de Compose (`AndroidView`), con los tiles estándar de OSM (`MAPNIK`): sin clave ni
cuenta. Se identifica la app en el User-Agent y se muestra "© OpenStreetMap contributors", como pide la
política de uso de los tiles; la caché de tiles va al directorio de caché de la app.
Riesgos asumidos: osmdroid está en modo mantenimiento (sin versiones nuevas) y los tiles públicos de OSM no
son para tráfico alto. Si la app crece, se cambia la fuente de tiles (una línea en `OsmMap.kt`) por un
proveedor con plan gratis/pago, o se migra a MapLibre. Descartado por ahora: MapLibre (más pesado y su
versión Compose exige un Compose más nuevo) y Google Maps (D-003).
La ubicación usa `LocationManager` del sistema (GPS o red) en lugar de Google Play Services: una
dependencia menos y funciona en teléfonos sin Google. El permiso es opcional: sin él, el mapa se centra en
la plaza. Si el usuario está fuera de la zona de servicio, también se centra en la plaza y se le avisa.

### D-022 · El mapa no consulta la BD hasta que existan las tablas — 2026-12-10 — aceptada
La Fase 5 deja el mapa con capas, filtros y radio funcionando sobre una interfaz `MapPointsRepository`
que por ahora devuelve una lista vacía. Las fases 6 (negocios) y 8 (perdidas / adopción) la reemplazan por
una consulta en Supabase que filtre por radio en la BD. La zona de servicio y el radio de búsqueda se leen
de `app_config` (con los valores de la migración como respaldo si no hay red); el radio elegido se
recuerda en el teléfono.

### D-023 · Negocios: lectura pública por funciones que ocultan lo que no corresponde — 2026-12-10 — aceptada
La tabla `businesses` solo la leen directamente el dueño y el admin. El resto (mapa y ficha) lee por
`businesses_near`, `business_public` y `business_products_public` (`SECURITY DEFINER`), que devuelven solo
negocios verificados y ponen en null los datos Pro (teléfono, descripción, fotos, enlaces) y el stock cuando
el Pro no está vigente. Así un negocio sin Pro no expone su teléfono aunque alguien llame a la API directo.
El filtro por radio también se hace en la BD (caja + haversine), y el radio se recorta a los límites de
`app_config`. Estado, verificación y Pro no tienen permiso de escritura desde la API: solo cambian con las
funciones `admin_review_business` y `admin_set_business_pro`, que verifican `is_admin()`.
Descartado: vistas con `security_invoker` (no pueden ocultar columnas según el Pro de cada fila).

### D-024 · Cambiar nombre, tipo o ubicación de un negocio exige re-verificarlo — 2026-12-10 — aceptada
El admin verifica visitando el local; si el dueño después lo mueve o le cambia el nombre, esa verificación
ya no vale. El trigger lo vuelve a `pendiente` (sale del mapa) hasta que el admin lo revise de nuevo. Lo
mismo pasa si estaba rechazado: corregir los datos lo reenvía a revisión. Los datos Pro (descripción,
fotos, teléfono…) se editan sin re-verificar. Las fotos referenciadas deben ser claves del Worker subidas
por el mismo dueño (la BD lo comprueba con el id que va dentro de la clave).

### D-025 · Datos Pro y stock: se guardan solo con Pro vigente; al vencer, se ocultan sin borrarse — 2026-12-10 — aceptada
Cargar o cambiar datos Pro y productos exige Pro vigente (trigger). Si el Pro vence, los datos y el stock
quedan guardados pero no se muestran a nadie más; al renovar, vuelven a aparecer. El dueño siempre puede
quitar datos y borrar productos. El MVP no tiene pagos: el admin activa el Pro con una fecha de
vencimiento (1, 3, 6 o 12 meses desde el panel).

### D-026 · Créditos: saldo en `profiles.credits` + historial; solo funciones de la BD los mueven — 2026-12-10 — aceptada
El saldo vive en una columna con `CHECK >= 0` y cada movimiento queda en `credit_transactions` con el
saldo resultante. Ninguna cuenta puede escribir ninguno de los dos desde la API: suman y cobran
`grant_credits` y `spend_credits`, que no son llamables desde la app. El cobro es un único `UPDATE ...
WHERE credits >= cantidad` (dos cobros simultáneos no dejan saldo negativo) y lo hacen las funciones que
publican, en la misma transacción: si la publicación falla, el cobro se deshace. El admin suma o quita
de 1 a 100 por movimiento (`app_config.admin_credit_adjust_max`) buscando la cuenta por celular. Las
cuentas de negocio no usan créditos (el Pro se asigna aparte, D-025).

### D-027 · Publicaciones: una tabla para perdidas y adopción; "vencida" se calcula — 2026-12-10 — aceptada
Perdidas y adopción comparten casi todo (foto, especie, ubicación, estado, contacto), así que van en una
sola tabla `posts` con `kind`; los campos propios de cada tipo se exigen con `CHECK`. "Encontrada" y
"adoptada" se guardan como `resuelta`. El vencimiento a los 30 días no necesita una tarea programada:
cada publicación guarda `expires_at` y "vencida" es "activa con `expires_at` pasado", calculado en las
consultas (`post_is_live`). Así no hay que activar `pg_cron` y nunca queda una vencida visible por un
job atrasado. El contacto del dueño (nombre y celular) se entrega solo a usuarios con sesión y solo en
publicaciones vigentes, por la función de la ficha (spec 5.3). Los avistamientos son gratis, de
cualquier cuenta, y solo sobre perdidas vigentes.

### D-028 · Mascotas y recordatorios: límites en la BD, historial aparte y notificaciones con WorkManager — 2026-12-10 — aceptada
Las mascotas y recordatorios se escriben directo en sus tablas (RLS: cada uno lo suyo) y el límite lo
controla un trigger que bloquea el perfil al crear, así dos altas simultáneas no lo pasan. Los cupos
comprados se guardan como cantidad (`profiles.extra_pets` / `extra_reminders`), no como créditos
gastados: si cambia la equivalencia en `app_config`, lo ya comprado no cambia. Ampliar (`buy_extension`)
cobra 1 crédito y suma el cupo en la misma transacción (D-026).
La tabla `reminders` guarda solo los **activos** (así "6 activos" es un simple conteo). Marcar hecho
(`complete_reminder`) copia el recordatorio a `reminder_log`; si se repite, avanza al próximo paso que
quede en el futuro (uno atrasado no genera una fila por cada semana perdida), y si no, se borra.
Las notificaciones son locales con **WorkManager** (una tarea por recordatorio, con demora hasta la
fecha): sobrevive a reinicios del teléfono sin pedir el permiso de alarmas exactas, a cambio de que el
aviso pueda llegar unos minutos tarde con el teléfono en reposo, aceptable para vacunas o baños. La app
reprograma todo al iniciar sesión y tras cada cambio, y lo borra al cerrar sesión. Un recordatorio
repetido avisa una vez por fecha: el próximo aviso se programa al marcarlo hecho.

### D-029 · Moderación: reportes pendientes por contenido; el admin restaura u oculta y cierra la revisión — 2026-12-10 — aceptada
Una sola tabla `reports` para publicaciones, avistamientos y negocios (`target_type` + `target_id`). El
"cada usuario cuenta una vez" (D-012) se aplica sobre los reportes **pendientes** con un índice único
parcial: cuando el admin resuelve, los reportes se cierran (`restaurado` u `oculto`) y, si el contenido
vuelve a mostrarse, puede juntar reportes para una revisión nueva. El ocultado reutiliza lo que ya existía
(`posts.status = 'oculta'`, `sightings.hidden`) y agrega `businesses.hidden`, que las funciones públicas
de negocios pasan a respetar. Reportar lo hace una función (no se escribe la tabla) que valida que el
contenido sea visible y ajeno, y serializa los reportes de un mismo contenido con un lock para que el
umbral no se saltee. Reportar dos veces no es un error: la app agradece igual.

### D-030 · Migraciones remotas por la Management API con token personal — 2026-12-10 — aceptada
`supabase/apply_remote.ps1` aplica una migración (o, con `-Test`, corre su test, que termina en ROLLBACK)
mandando el archivo entero a `POST /v1/projects/<ref>/database/query`. El token personal va en
`local.properties` (`SUPABASE_ACCESS_TOKEN`), nunca en Git ni en la app; la app sigue usando solo la clave
publicable. Así las migraciones y sus tests se pueden correr sin abrir el panel. Diferencia a tener en
cuenta: en Supabase, `revoke ... from public` deja sin permiso a `authenticated` si no hay un `grant`
explícito (en el Postgres local de los tests no pasaba); las funciones internas se prueban como dueño.

### D-031 · Tests de UI con fakes compartidos; APK de prueba firmado en debug — 2026-12-10 — aceptada
Los fakes de repositorios viven en `app/src/sharedTest/java` y los usan los tests unitarios y los de UI
(`androidTest`), sin duplicarlos. Los tests de UI (Compose) cubren los flujos críticos de la spec 7
(registro, login y publicar) pasando a cada pantalla su ViewModel armado con fakes: no tocan Supabase.
Se corren con `.\gradlew.bat connectedDebugAndroidTest "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"`
(sin esa opción Gradle desinstala la app al terminar y se pierde la sesión del emulador).
El APK de prueba es el debug (`dist/PatitaHub-1.0-prueba.apk`, fuera de Git): se instala en cualquier
Android sin manejar una clave de firma. Para publicar en Play Store hará falta un keystore propio (que
va fuera de Git) y revisar las reglas de R8 del build release.

### D-032 · Datos de prueba reproducibles y fáciles de borrar — 2026-12-10 — aceptada
Los datos de demostración (veterinarias y tiendas gratis y Pro con stock, un negocio pendiente y uno
rechazado, perdidas, adopciones, avistamientos, cuentas con créditos) se generan con scripts de Node en
`supabase/seed/` y se cargan por la Management API (D-030). Todas las filas usan ids `de000000-…` y
celulares `+591 6999 00xx`, así `seed_demo_clean.sql` los borra sin tocar cuentas reales. Las cuentas de
prueba no tienen PIN utilizable: sirven para mirar, no para entrar. Las fotos se dibujan localmente (sin
bajar imágenes de terceros) y se suben a R2 con `wrangler` con claves válidas para `media_key_owner`.

### D-033 · Panel admin: pestaña Usuarios con buscador; Negocios lista todo — 2026-12-10 — aceptada
La pestaña Créditos (búsqueda exacta por celular) se reemplaza por **Usuarios**: lista todas las cuentas
(`admin_list_users`, 0007) con buscador por nombre, celular o negocio, filtro por tipo de cuenta y el
botón "Créditos" en cada una (sumar o quitar con confirmación, como antes). **Negocios** deja de pedir
una lista por estado: trae todos una vez y filtra y busca en la app (son pocos), ordenados pendientes
primero, después ocultos y por nombre, con contadores en los filtros e insignias de estado, Pro y oculto.
En el mapa, los negocios Pro tienen pin más grande con su color y encima de los demás; tocar un negocio
abre una vista previa (los Pro muestran logo, horario, descripción y hasta 8 productos del stock).

### D-034 · Identidad visual: celeste y blanco, íconos propios y logo — 2026-12-10 — aceptada
Reemplaza la paleta de D-013. Tres colores: **celeste** (`#B5E3F8`), **blanco** y **celeste medio**
(`#0077B6`, con contraste suficiente para texto blanco); el resto son tintes de esos y el rojo de error.
(Reemplazado por D-038.) La app es **siempre clara**, aunque el celular esté en modo oscuro: si no, el blanco desaparecería.
Los íconos salen de los SVG de `Assets/` (básico = sin seleccionar, relleno = seleccionado) con
`node Assets/convertir.mjs`. En el mapa cada punto lleva su ícono: veterinaria, tienda, huella (perdida) o
corazón (adopción); los negocios Pro siguen más grandes y con el color que eligieron (D-033). El logo es
una huella con un corazón: ícono de la app, bienvenida, arranque y carga. El arranque usa el splash nativo
(sin dependencias nuevas) y `LoadingScreen` repite el logo en el mismo lugar para que no salte.

### D-035 · Salida a producción: firma, web de descarga y limpieza — 2026-12-16 — aceptada
**Firma.** El APK release se firma con una clave propia (`keystore/patitahub-release.jks`); la ruta y la
contraseña están en `local.properties` (`RELEASE_*`). Nada de eso va a Git. Si se pierden, no se puede
actualizar la app a quienes ya la instalaron: tendrían que desinstalarla.

**Optimización (R8).** Se usa completa: la parcial por paquetes separaba clases de Kotlin y la app no
abría. Hicieron falta dos ajustes: una regla para el constructor de las bases de Room (la usa
WorkManager) y registrar a mano el cargador de red de Coil. **Antes de publicar hay que probar el APK
release**, no solo el debug: ninguna de las tres fallas aparecía en los tests.

**Web.** Página estática en `web/`, sin scripts ni rastreo, servida gratis por Cloudflare como Worker de
archivos estáticos (`wrangler.jsonc`). Para publicar una versión nueva: subir `versionCode` y
`versionName`, `.\gradlew.bat assembleRelease`, copiar el APK a `web/PatitaHub.apk`, actualizar versión y
tamaño en `web/index.html` y correr `npx wrangler deploy` en la raíz.

**Limpieza.** Antes de borrar se guarda una copia completa en `backups/`. El script conserva la cuenta
admin con su PIN y la configuración, y aborta si no encuentra exactamente un admin.

### D-036 · Panel admin con portada y barra inferior — 2026-12-16 — aceptada
El panel abre en **Resumen**: primero lo que necesita una acción (negocios por verificar, reportes, Pro
que vencen en 7 días), después los totales y los últimos créditos. Una sola función, `admin_dashboard`,
calcula todo en la base. Las pestañas de arriba pasaron a la barra inferior, con avisos en Negocios y
Reportes. Cada tarjeta muestra solo las acciones de su estado; el resto va en un menú.

### D-037 · Precios en créditos y Pro pagado con créditos — 2026-12-18 — aceptada
La app sigue siendo gratuita; algunas funciones usan créditos, que carga el equipo de PatitaHub después
de cobrar (efectivo o QR). **1 crédito = Bs 1** y la **recarga mínima es de 10 créditos** (la BD la valida en
`admin_adjust_credits`; quitar, para corregir, no tiene mínimo).

| Uso | Créditos |
|---|---|
| Publicar mascota perdida | 3 |
| Publicar adopción | 2 (más barata, para promoverla) |
| +1 mascota o +3 recordatorios (D-011) | 1 |
| Plan Pro de un negocio | 50 por 30 días |

**Pro como suscripción (SaaS).** El negocio verificado lo compra solo, desde Mi negocio, con
`buy_business_pro()`: cobra y extiende en la misma transacción. Renovar antes de que venza suma 30 días al
vencimiento vigente, así no se pierden días; si ya venció, cuenta desde hoy. Los negocios ahora también ven
su saldo e historial en Cuenta. `admin_set_business_pro` queda para cortesías y correcciones.
Precios en `app_config` (migración 0009): se cambian sin publicar otra versión de la app.

### D-038 · Modo oscuro, logo arriba y datos de prueba en producción — 2026-12-22 — aceptada
**Modo oscuro.** Reemplaza el "siempre clara" de D-034. En Cuenta › Apariencia se elige Automática (sigue al
celular, valor inicial), Clara u Oscura; se guarda en el celular, no en la cuenta. Paleta oscura propia: azules
de noche con el celeste como color de acción. Desde Android 12 la elección también se le pasa al sistema, para
que la pantalla de arranque salga del mismo color. El mapa se oscurece con un filtro sobre las calles
(`MapNight.kt`), sin otro proveedor de mapas; los marcadores no cambian de color.

**Logo.** `BrandTopBar` (logo y nombre) va arriba de todas las pestañas de `Home`, debajo de la barra de estado.

**Datos de prueba.** Se vuelven a cargar en la base real, a pedido, para mostrar la app con contenido. Nombres
inventados, sin enlaces a redes y con celulares `+591 6000 00xx` también inventados. Como la app es pública,
hay que borrarlos con `seed_demo_clean.sql` antes de difundirla.

### D-039 · Opciones: foto de perfil, tema y color principal — 2026-12-22 — aceptada
Pantalla propia, que se abre con el engranaje de la barra superior o desde Cuenta (reemplaza la tarjeta
"Apariencia" de D-038, que no se encontraba fácil). Tema: **Blanco, Negro o Sistema**; los fondos oscuros pasan
de azul de noche a casi negro. Color principal: azul (marca), turquesa, verde, lila, rosa o naranja.
Tema y color se guardan en el celular.

**Cómo se arma cada color.** No hay seis paletas a mano: `AppColor` gira el tono de la azul **sin cambiar la
luminancia**, así el contraste de los textos es el mismo con todos (hay un test que lo mide). Por eso el naranja
se ve oscuro. No hay rojo, para no confundirlo con los errores. El logo de la barra y los marcadores del mapa
siguen el color; el ícono de la app y el arranque quedan azules.

**Foto de perfil.** Solo cuentas de usuario y admin; los negocios usan su logo (lo valida la BD, migración 0010).
Tipo `profile` en el Worker. Por ahora se ve solo en la cuenta propia. Al cambiarla o quitarla se borra la
anterior de R2.
