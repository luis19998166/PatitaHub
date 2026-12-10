# PatitaHub — instrucciones para Claude

App Android (Kotlin + Compose + M3) + Supabase + Cloudflare R2. Idioma del proyecto y docs: español.

## Antes de trabajar
1. Leer `docs/00_ESPECIFICACION_MVP.md` (alcance) y `docs/ROADMAP.md` (fase actual).
2. Revisar `docs/DECISIONES.md` antes de cambiar algo de arquitectura.

## Reglas
- Toda decisión nueva → entrada en `docs/DECISIONES.md`. Todo avance → `docs/CHANGELOG.md` y `ROADMAP.md`.
- Toda tabla/función SQL → migración numerada en `supabase/migrations/` + `docs/03_BASE_DE_DATOS.md`.
- Toda pantalla/ruta nueva → `docs/04_RUTAS.md`.
- Créditos, límites y zona de servicio se validan en la BD, nunca solo en la app.
- Nunca poner claves secretas en el código ni en Git: van en `local.properties` / secrets del Worker.
- Cada fase cierra con build + tests + docs + commit.

## Uso de modelos (ahorro de tokens)
- Arquitectura, SQL/RLS/seguridad y bugs difíciles: modelo principal, inline.
- Pantallas bien especificadas y repetitivas: subagente de modelo intermedio con instrucciones precisas.
- Sincronizar docs, renombres y tareas mecánicas: modelo liviano.
- No abrir subagentes para tareas chicas (arrancan sin contexto y gastan más).

## Entorno
- Claves en `local.properties` (ya cargadas): `SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY`. Exponerlas a la app vía `BuildConfig` en `app/build.gradle.kts`.
- Windows, proyecto en `C:\Dev\PatitaHub`, pruebas en el emulador de Android Studio.
- Si Claude tiene terminal local (pestaña Code), compilar y testear con `.\gradlew.bat assembleDebug`
  y `.\gradlew.bat testDebugUnitTest` antes de cerrar cada tarea. Si no la tiene, pedir el resultado al usuario.
- Si se tocan archivos de Gradle (`*.gradle.kts`, `libs.versions.toml`), avisar al usuario que haga
  **File › Sync Project with Gradle Files** en Android Studio: si no, el editor marca "Unresolved reference"
  aunque el build compile.
- Confirmado por el usuario (2026-12-10): PIN de 6 dígitos (D-004), foto obligatoria en adopción (D-010),
  1 crédito = +1 mascota / +3 recordatorios (D-011), zona de ~9 km (D-007), ocultado con 3 reportes (D-012).
