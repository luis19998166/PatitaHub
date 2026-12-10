# 04 · Rutas y navegación

> Navigation Compose con **rutas tipadas** (`@Serializable`), definidas en
> `app/src/main/java/com/patitahub/app/navigation/Routes.kt`.
> Estado: ⬜ placeholder · ✅ implementada.

## Grafo raíz (`PatitaHubNavHost`)

| Ruta | Argumentos | Pantalla | Fase | Estado |
|---|---|---|---|---|
| `Welcome` | — | Bienvenida: registrarse como usuario / negocio, o iniciar sesión | 1 | ✅ |
| `Register` | `accountType`: `usuario` \| `negocio` | Registro (celular + PIN) | 3 | ⬜ |
| `Login` | — | Login con celular + PIN | 3 | ⬜ |
| `Home` | `accountType`: `usuario` \| `negocio` \| `admin` | Contenedor con barra inferior (ver abajo) | 1 | ✅ |
| `Admin` | — | Panel de administración (solo rol `admin`) | 10 | ⬜ |

- Entrar a `Home` borra el historial (no se vuelve con "atrás" a la bienvenida).
- "Cerrar sesión" vuelve a `Welcome` y borra el historial. En la Fase 3 además cierra la sesión de Supabase.
- **Modo desarrollo** (solo builds debug): la bienvenida muestra accesos directos a `Home` como
  usuario / negocio / admin, para probar pantallas antes de tener login. Se quitan al cerrar la Fase 3.

## Pestañas de `Home` (`HomeScaffold`)

| Cuenta | Pestañas (en orden) |
|---|---|
| `usuario` | Mapa · Encuentra · Mis mascotas · Cuenta |
| `negocio` | Mi negocio · Stock · Mapa · Cuenta |
| `admin` | Igual que usuario; el panel se abre desde Cuenta |

| Ruta | Pantalla | Fase | Estado |
|---|---|---|---|
| `MapTab` | Mapa OSM con negocios, perdidas y adopción | 5 | ⬜ |
| `LostPetsTab` | Encuentra mi mascota (perdidas, avistamientos, adopción) | 8 | ⬜ |
| `MyPetsTab` | Mis mascotas y recordatorios | 9 | ⬜ |
| `MyBusinessTab` | Perfil del negocio (gratis / Pro) | 6 | ⬜ |
| `StockTab` | Stock del negocio (Pro) | 6 | ⬜ |
| `AccountTab` | Cuenta: tipo de cuenta, estado de Supabase, acceso a admin, cerrar sesión | 3 | ⬜ (diagnóstico) |

Cada pestaña guarda y restaura su estado al cambiar de pestaña (`saveState` / `restoreState`).
