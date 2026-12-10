# 04 · Rutas y navegación

> Navigation Compose con **rutas tipadas** (`@Serializable`), definidas en
> `app/src/main/java/com/patitahub/app/navigation/Routes.kt`.
> Estado: ⬜ placeholder · ✅ implementada.

## Grafo raíz (`PatitaHubNavHost`)

| Ruta | Argumentos | Pantalla | Fase | Estado |
|---|---|---|---|---|
| `Welcome` | — | Bienvenida: registrarse como usuario / negocio, o iniciar sesión | 1 | ✅ |
| `Register` | `accountType`: `usuario` \| `negocio` (preselección; se puede cambiar en la pantalla) | Registro: nombre, apellido, celular, PIN y confirmación | 3 | ✅ |
| `Login` | — | Login con celular + PIN | 3 | ✅ |
| `Home` | `accountType`: `usuario` \| `negocio` \| `admin` | Contenedor con barra inferior (ver abajo) | 1 | ✅ |
| `Admin` | — | Panel de administración (solo rol `admin`). Fase 6: revisión de negocios (verificar, rechazar con motivo, activar o quitar Pro). Créditos (7) y reportes (10) se suman después | 6 / 10 | 🟡 negocios ✅ |
| `BusinessEdit` | — | Crear o editar los datos básicos del negocio propio: nombre, tipo y ubicación con mapa (pin fijo al centro) | 6 | ✅ |
| `BusinessProEdit` | — | Personalización Pro: teléfono, descripción, horario, color, enlaces, logo y portada | 6 | ✅ |
| `ProductEdit` | `productId`: id o null (nuevo) | Crear, editar o borrar un producto del stock | 6 | ✅ |
| `BusinessDetail` | `businessId` | Ficha pública de un negocio verificado: cómo llegar; con Pro, llamar, WhatsApp, redes, horario y stock. Se abre al tocar un negocio en el mapa | 6 | ✅ |
| `MediaTest` | — | Diagnóstico de fotos: elegir, comprimir, subir al Worker, ver y borrar. Solo builds debug (botón en Cuenta) | 4 | ✅ |

**La sesión manda (D-017).** `PatitaHubApp` observa `AuthRepository.authState`:
- `Loading` → pantalla de carga (al abrir la app, mientras se lee la sesión guardada y el perfil).
- `ProfileError` → "No pudimos cargar tu cuenta" con Reintentar / Cerrar sesión.
- `SignedOut` → grafo con inicio en `Welcome`. Si estaba dentro de la app (cualquier pantalla que no sea de auth), vuelve a `Welcome` borrando el historial.
- `SignedIn` → grafo con inicio en `Home`. Al registrarse o entrar, va a `Home` borrando el historial.

Las pantallas de registro y login no navegan: solo llaman al repositorio. Los accesos de "modo desarrollo"
de la Fase 1 se quitaron.

## Pestañas de `Home` (`HomeScaffold`)

| Cuenta | Pestañas (en orden) |
|---|---|
| `usuario` | Mapa · Encuentra · Mis mascotas · Cuenta |
| `negocio` | Mi negocio · Stock · Mapa · Cuenta |
| `admin` | Igual que usuario; el panel se abre desde Cuenta |

| Ruta | Pantalla | Fase | Estado |
|---|---|---|---|
| `MapTab` | Mapa OSM: ubicación (permiso opcional), radio 1–15 km, capas negocios / perdidas / adopción y filtro veterinaria / tienda, zona de servicio. Negocios verificados desde la Fase 6 (tocar uno abre `BusinessDetail`); perdidas y adopción en la Fase 8 | 5 / 6 | ✅ |
| `LostPetsTab` | Encuentra mi mascota (perdidas, avistamientos, adopción) | 8 | ⬜ |
| `MyPetsTab` | Mis mascotas y recordatorios | 9 | ⬜ |
| `MyBusinessTab` | Mi negocio: registrarlo, estado de verificación (pendiente / verificado / rechazado con motivo), estado del Pro y accesos a editar | 6 | ✅ |
| `StockTab` | Stock (Pro): lista de productos, disponible / agotado, agregar y editar | 6 | ✅ |
| `AccountTab` | Cuenta: nombre, celular, tipo de cuenta, acceso a admin (solo admin), cerrar sesión | 3 | ✅ |

Cada pestaña guarda y restaura su estado al cambiar de pestaña (`saveState` / `restoreState`).
