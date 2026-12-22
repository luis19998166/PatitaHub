# 05 · Fotos (Cloudflare R2 + Worker)

> Decisiones: D-006 (Worker con binding a R2) y D-019 (lectura pública por clave, BD guarda la clave).
> Código: `worker/` (Worker) y `app/.../core/media/` (app).

## Cómo funciona

```
App ──(foto JPEG + token de Supabase)──► POST /upload?kind=pet ──► Worker ──► valida token en Supabase
                                                                      └──► guarda en R2: pet/<usuario>/<uuid>.jpg
App / Coil ◄────────────── GET /media/<clave> ◄── Worker ◄── R2
```

| Endpoint | Quién | Respuesta |
|---|---|---|
| `POST /upload?kind=<tipo>` | Usuario con sesión (`Authorization: Bearer <access token>`) | `201 {key, url}` |
| `GET /media/<clave>` | Cualquiera que tenga la clave | La foto, con caché de 1 año (`immutable`) |
| `DELETE /media/<clave>` | Solo el dueño (su id está en la clave) | `204` |

Tipos (`kind`): `pet`, `lost`, `sighting`, `adoption`, `product`, `logo`, `cover`, `profile`.

**Reglas del Worker**
- El token se valida contra `SUPABASE_URL/auth/v1/user`: sin sesión válida no se sube ni se borra nada.
- Se acepta solo JPEG, PNG o WebP, **detectado por los bytes** (no por lo que declara el cliente). Máximo 5 MB.
- La clave la arma el Worker: `<tipo>/<id del usuario>/<uuid>.<ext>`. El cliente no elige nombres ni rutas.
- Errores: `400` tipo inválido o vacío · `401` sin sesión · `403` borrar foto ajena · `404` no existe ·
  `413` muy grande · `415` no es imagen · `500` error interno (sin detalles).

**En la app**
- `ImageCompressor`: corrige la rotación EXIF, reduce a 1600 px de lado mayor y guarda JPEG (~0,5 MB).
  Al re-codificar se **pierden los metadatos EXIF, incluida la ubicación GPS** de la foto.
- `MediaRepository.upload(kind, bytes)` / `delete(key)` / `urlFor(key)`.
- En la BD (fases 6–9) se guarda solo la **clave**; la URL se arma con `urlFor`.
- Las imágenes se muestran con Coil (`AsyncImage`), que las cachea en el teléfono.
- Pantalla de diagnóstico **"Probar subida de fotos (debug)"** en Cuenta, solo en builds debug.

## Estado
Desplegado el 2026-12-10 en `https://patitahub-media.patitahub-media-worker.workers.dev` (secretos cargados).
Verificado en producción: sin token → 401, token inválido → 401, subida real desde el emulador
(foto de 3000×2000 → JPEG 1600×1066 de 29 KB, `Cache-Control: immutable`), y borrado por el dueño → 404 después.

## Desplegar el Worker
Desde `worker/` (requiere Node y `npx wrangler login`, ver `01_GUIA_SETUP.md` parte C):

```powershell
cd worker
npx wrangler deploy --config wrangler.toml   # sin --config toma la de la web (raíz)
npx wrangler secret put SUPABASE_URL              # pegar la URL del proyecto
npx wrangler secret put SUPABASE_PUBLISHABLE_KEY  # pegar la clave publicable
```

`deploy` muestra la URL (`https://patitahub-media.<cuenta>.workers.dev`). Agregarla a `local.properties`:

```properties
MEDIA_WORKER_URL=https://patitahub-media.<cuenta>.workers.dev
```

y recompilar la app. Ninguno de estos valores va a Git.

## Tests
- Worker: `cd worker; node --test` (sin dependencias; usa un R2 y un Supabase falsos).
- App: `WorkerMediaRepositoryTest` (servidor HTTP simulado) e `ImageSizingTest`.

## Límites y pendientes
- Plan gratis de R2: 10 GB y 10 M lecturas/mes. Plan gratis de Workers: 100 000 pedidos/día.
- Sin límite de subidas por usuario todavía; si hace falta se agrega un contador en el Worker
  (Rate Limiting binding) o en la BD.
- Las fotos que queden sin uso (p. ej. se subió pero no se publicó) se limpiarán con una tarea
  programada cuando existan las tablas que las referencian (fases 8–9).
