# 00 · Especificación del MVP — PatitaHub

> Documento maestro ("prompt maestro"). Es la fuente de verdad del alcance. Si algo cambia, se
> actualiza aquí y se registra en `DECISIONES.md`.
> Última actualización: 2026-12-10

## 1. Qué es
App Android para dueños de mascotas en **Santa Cruz de la Sierra, Bolivia** (del centro al 8.º anillo).
Es un **SaaS para veterinarias y tiendas de mascotas**: se registran gratis en el mapa y pagan un plan
Pro para mostrar stock, teléfono y un perfil personalizado. Los usuarios comunes usan la app gratis y
compran **créditos** para publicar mascotas perdidas / en adopción y ampliar su panel de mascotas.

## 2. Plataforma y stack
| Área | Elección |
|---|---|
| App | Android nativo, **Kotlin + Jetpack Compose**, **Material Design 3** |
| Min SDK | 26 (Android 8.0) |
| Arquitectura | MVVM, módulo único organizado por *features*, Hilt (DI), Navigation Compose, Coroutines/Flow |
| Backend | **Supabase** (Postgres + PostGIS + Auth + RLS + funciones RPC) |
| Fotos | **Cloudflare R2** detrás de un **Worker** (subida autenticada + lectura) |
| Mapa | **OpenStreetMap** (librería osmdroid u equivalente; decisión final en `DECISIONES.md`) |
| Recordatorios | Notificaciones locales (WorkManager/AlarmManager), datos sincronizados en Supabase |
| Contacto | Botones **WhatsApp** (`wa.me/591…`) y **llamada** (`tel:`) — sin chat propio |
| Pagos | **Ninguno en el MVP**: créditos y plan Pro se asignan desde el panel admin |
| Idioma | Solo español |

## 3. Cuentas y registro
- **Tipos de cuenta**: `usuario`, `negocio`, `admin`. Se elige usuario/negocio al registrarse.
  `admin` solo se asigna a mano en la base de datos.
- **Un número = una cuenta** (en toda la app). Un negocio necesita un número distinto al personal.
- **Registro**: nombre + apellido + celular boliviano + **PIN de 6 dígitos** (ver D-004).
- **Validaciones del celular** (app **y** base de datos):
  - 8 dígitos, empieza con 6 o 7. Se normaliza a `+5916XXXXXXX` / `+5917XXXXXXX`.
  - Restricción `UNIQUE` en BD + `CHECK` de formato → imposible duplicar aunque se escriba con espacios o con/sin +591.
- Nombre y apellido: obligatorios, 2–50 caracteres cada uno.
- Sin login con Google. Sin SMS (se agrega más adelante).

## 4. Zona de servicio
- Santa Cruz, del centro (Plaza 24 de Septiembre) al 8.º anillo.
- Implementación MVP: círculo de ~9 km alrededor del centro, **valor configurable** en BD (`app_config`).
  Todo punto (negocio, pérdida, avistamiento, adopción) fuera de la zona se rechaza en la BD.
- El usuario ajusta el **radio de búsqueda**: 1–15 km, por defecto 3 km, centrado en su ubicación
  (o en el centro de la ciudad si no da permiso de ubicación).

## 5. Módulos

### 5.1 Mapa
- Muestra, dentro del radio elegido: negocios **verificados** (veterinarias / tiendas), mascotas
  **perdidas activas**, mascotas en **adopción activas**.
- Filtros por capa (negocios / perdidas / adopción) y por tipo de negocio.
- Tocar un marcador abre su ficha.

### 5.2 Negocios (veterinaria / tienda de mascotas)
- **Gratis**: nombre, ubicación (pin en el mapa), tipo (`veterinaria` | `tienda`).
- **Pro** (activado por admin, con fecha de vencimiento):
  - Teléfono → botones de llamada y WhatsApp.
  - **Stock**: productos con nombre, marca, precio (Bs) y foto; marcar disponible / agotado.
  - **Personalización**: logo, foto de portada, descripción, horario de atención, color de acento
    (paleta M3 predefinida), enlaces a Facebook / Instagram, y una insignia "Pro" en la ficha.
- **Verificación**: un negocio nuevo queda `pendiente` y **no aparece en el mapa** hasta que un admin lo
  marque `verificado` (tras visitarlo). También puede quedar `rechazado` con motivo.

### 5.3 Encuentra mi mascota
**Mascota perdida** — cuesta **2 créditos**
- Nombre de la mascota, especie, **foto obligatoria**, fecha y hora de pérdida, lugar (pin), descripción opcional.
- Visible para todos los usuarios registrados. Botones WhatsApp / llamada al dueño.
- **Avistamientos** (gratis, cualquier usuario): **foto obligatoria**, ubicación, fecha/hora, comentario opcional.
  El dueño los ve en el mapa de su publicación.
- Estados: `activa` → `encontrada` (la marca el dueño) | `vencida` (a los 30 días) | `oculta` (moderación).

**Adopción** — cuesta **2 créditos**
- Especie, ubicación, motivo, **foto obligatoria** (D-010); nombre y edad aproximada opcionales.
- Cualquier usuario la ve **sin créditos** y contacta por WhatsApp / llamada.
- Estados: `activa` → `adoptada` | `vencida` (30 días) | `oculta`.

### 5.4 Perfil y mascotas
- Ficha de mascota: nombre, especie, raza, sexo, fecha de nacimiento aproximada, foto, notas.
- Recordatorios: tipo (vacuna, desparasitación, baño, consulta, medicamento, otro), fecha/hora,
  repetición (ninguna, semanal, mensual, anual), notificación local. Marcar como hecho → queda en historial.
- **Límite gratis**: 2 mascotas y 6 recordatorios activos en total.
- **Ampliación con créditos** (D-011, valores configurables en `app_config`):
  1 crédito = +1 mascota (permanente); 1 crédito = +3 recordatorios (permanente).

### 5.5 Créditos
- Saldo inicial: 0. Solo los asigna un admin (MVP).
- Cada movimiento queda en un historial (`credit_transactions`) con motivo y referencia.
- **El cobro ocurre en la BD**, dentro de la misma función que crea la publicación (todo o nada).
  La app nunca descuenta ni suma créditos por su cuenta.

### 5.6 Reportes / moderación
- Cualquier usuario puede reportar una publicación, avistamiento o negocio, con motivo.
- Con **3 reportes distintos** el contenido se oculta automáticamente hasta revisión del admin (D-012).

### 5.7 Panel administrativo (dentro de la app, solo rol `admin`)
- Buscar usuario por celular y asignar créditos.
- Verificar / rechazar negocios; activar / desactivar Pro con fecha de vencimiento.
- Revisar reportes: restaurar u ocultar contenido.

## 6. Navegación (borrador — detalle en `04_RUTAS.md`)
- **Auth**: Bienvenida → Registro (usuario / negocio) → Login con celular + PIN.
- **Usuario** (barra inferior): Mapa · Encuentra mi mascota · Mis mascotas · Cuenta.
- **Negocio** (barra inferior): Mi negocio · Stock · Mapa · Cuenta.
- **Admin**: acceso desde Cuenta.

## 7. Calidad
- **Tests unitarios** (JUnit, MockK, Turbine): validaciones, ViewModels, repositorios.
- **Tests de UI** (Compose testing) en los flujos críticos: registro, login, publicar.
- **Tests SQL** de reglas de BD: celular duplicado, formato, cobro de créditos, saldo insuficiente,
  límites gratis, RLS (un usuario no puede tocar datos de otro), zona de servicio.
- Cada fase termina con: build OK + tests en verde + docs actualizadas + commit.

## 8. Fuera del MVP (más adelante)
Verificación por SMS, pagos reales (QR / Tigo Money / Play Billing), push notifications,
chat interno, iOS, panel web de administración, otras ciudades.
