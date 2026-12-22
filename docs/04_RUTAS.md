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
| `Admin` | — | Panel de administración (solo rol `admin`). Secciones en la barra inferior: Resumen (pendientes, totales y últimos créditos — D-036), Usuarios (todas las cuentas, buscador por nombre/celular/negocio, filtro por tipo, sumar o quitar créditos — D-033), Negocios (todos, con buscador, filtros con contadores; verificar, rechazar con motivo, Pro, volver a mostrar) y Reportes (fase 10: contenido reportado, restaurar u ocultar) | 6 / 7 / 10 / 12 | ✅ |
| `BusinessEdit` | — | Crear o editar los datos básicos del negocio propio: nombre, tipo y ubicación con mapa (pin fijo al centro) | 6 | ✅ |
| `BusinessProEdit` | — | Personalización Pro: teléfono, descripción, horario, color, enlaces, logo y portada | 6 | ✅ |
| `ProductEdit` | `productId`: id o null (nuevo) | Crear, editar o borrar un producto del stock | 6 | ✅ |
| `BusinessDetail` | `businessId` | Ficha pública de un negocio verificado: cómo llegar; con Pro, llamar, WhatsApp, redes, horario y stock. Se abre al tocar un negocio en el mapa | 6 | ✅ |
| `Settings` | — | Opciones: foto de perfil, tema y color principal (D-039). Se abre con el engranaje de la barra superior o desde Cuenta | 17 | ✅ |
| `MediaTest` | — | Diagnóstico de fotos: elegir, comprimir, subir al Worker, ver y borrar. Solo builds debug (botón en Cuenta) | 4 | ✅ |
| `CreditHistory` | — | Historial de créditos de la cuenta propia: saldo y movimientos (motivo, nota, fecha, monto) | 7 | ✅ |
| `PostCreate` | `kind`: `perdida` \| `adopcion` | Publicar: foto obligatoria, especie, nombre y fecha de pérdida (perdida) o motivo y edad (adopción), descripción, ubicación en el mapa, costo en créditos y saldo | 8 | ✅ |
| `PostDetailRoute` | `postId` | Ficha de una publicación: foto, datos, cómo llegar, contacto (WhatsApp / llamar), "La vi"; la dueña la marca encontrada / adoptada y ve los avistamientos en un mapa con su contacto. Se abre desde Encuentra y desde el mapa | 8 | ✅ |
| `SightingCreate` | `postId` | Avisar que se vio una mascota perdida: foto obligatoria, ubicación, fecha y hora, comentario | 8 | ✅ |
| `PetEdit` | `petId?` (null = nueva) | Crear o editar mascota: foto, nombre, especie, raza, sexo, nacimiento aproximado, notas; borrar | 9 | ✅ |
| `PetDetailRoute` | `petId` | Ficha de la mascota: datos, recordatorios activos (hecho, editar, agregar o ampliar) e historial | 9 | ✅ |
| `ReminderEdit` | `petId`, `reminderId?` | Crear o editar recordatorio: tipo, título, fecha y hora, repetición, notas; borrar | 9 | ✅ |
| — (diálogo) | contenido | "Reportar" (motivo + detalle) en la ficha de una publicación ajena vigente, en los avistamientos que ve la dueña y en la ficha de un negocio | 10 | ✅ |

**La sesión manda (D-017).** `PatitaHubApp` observa `AuthRepository.authState`:
- `Loading` → pantalla de carga (al abrir la app, mientras se lee la sesión guardada y el perfil).
- `ProfileError` → "No pudimos cargar tu cuenta" con Reintentar / Cerrar sesión.
- `SignedOut` → grafo con inicio en `Welcome`. Si estaba dentro de la app (cualquier pantalla que no sea de auth), vuelve a `Welcome` borrando el historial.
- `SignedIn` → grafo con inicio en `Home`. Al registrarse o entrar, va a `Home` borrando el historial.

Las pantallas de registro y login no navegan: solo llaman al repositorio. Los accesos de "modo desarrollo"
de la Fase 1 se quitaron.

## Pestañas de `Home` (`HomeScaffold`)
Todas llevan arriba `BrandTopBar` (logo, nombre y engranaje de Opciones — D-038, D-039).

| Cuenta | Pestañas (en orden) |
|---|---|
| `usuario` | Mapa · Encuentra · Mis mascotas · Cuenta |
| `negocio` | Mi negocio · Stock · Mapa · Cuenta |
| `admin` | Igual que usuario; el panel se abre desde Cuenta |

| Ruta | Pantalla | Fase | Estado |
|---|---|---|---|
| `MapTab` | Mapa OSM: ubicación (permiso opcional), radio 1–15 km, capas negocios / perdidas / adopción y filtro veterinaria / tienda, zona de servicio. Negocios verificados (fase 6; los Pro con pin más grande y su color; al tocar abre una vista previa — con stock si es Pro — y desde ahí `BusinessDetail`) y publicaciones vigentes de perdidas y adopción (fase 8, abre `PostDetailRoute`) | 5 / 6 / 8 / 12 | ✅ |
| `LostPetsTab` | Encuentra: pestañas Perdidas, En adopción (vigentes en el radio del mapa) y Mías (publicaciones propias); botón Publicar | 8 | ✅ |
| `MyPetsTab` | Mis mascotas: uso del plan, próximos recordatorios (marcar hecho), lista de mascotas, agregar (o ampliar con 1 crédito) | 9 | ✅ |
| `MyBusinessTab` | Mi negocio: registrarlo, estado de verificación (pendiente / verificado / rechazado con motivo), estado del Pro y accesos a editar. Desde D-037 muestra saldo y precio y permite **activar o renovar el Pro con créditos** (con confirmación) | 6 | ✅ |
| `StockTab` | Stock (Pro): lista de productos, disponible / agotado, agregar y editar | 6 | ✅ |
| `AccountTab` | Cuenta: nombre, celular, tipo de cuenta, saldo de créditos con acceso al historial (no en cuentas negocio, fase 7), acceso a admin (solo admin), cerrar sesión | 3 / 7 | ✅ |

Cada pestaña guarda y restaura su estado al cambiar de pestaña (`saveState` / `restoreState`).
