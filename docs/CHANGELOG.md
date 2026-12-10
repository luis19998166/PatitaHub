# Changelog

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
