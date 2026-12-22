// =============================================================================
// PatitaHub · Worker de fotos (D-006, D-019)
//
//   POST   /upload?kind=<tipo>   Sube una foto. Requiere sesión de Supabase (Bearer).
//   GET    /media/<clave>        Sirve una foto (pública por clave no adivinable).
//   DELETE /media/<clave>        Borra una foto. Solo su dueño.
//
// Variables (con `wrangler secret put`, no van en Git): SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY.
// Binding R2: MEDIA -> bucket patitahub-media (wrangler.toml).
// =============================================================================

export const MAX_BYTES = 5 * 1024 * 1024; // la app comprime a ~0,5 MB; esto es el tope duro

/** Tipos de foto permitidos (primera parte de la clave). */
export const KINDS = ['pet', 'lost', 'sighting', 'adoption', 'product', 'logo', 'cover', 'profile'];

const EXTENSIONS = { 'image/jpeg': 'jpg', 'image/png': 'png', 'image/webp': 'webp' };

const UUID = '[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}';
const UUID_RE = new RegExp(`^${UUID}$`);
/** Clave: <tipo>/<id del dueño>/<uuid>.<ext>  — impide rutas raras como "../". */
export const KEY_RE = new RegExp(`^(${KINDS.join('|')})/(${UUID})/${UUID}\\.(jpg|png|webp)$`);

const IMMUTABLE = 'public, max-age=31536000, immutable';

/** Tipo real según los primeros bytes (no se confía en el Content-Type que manda el cliente). */
export function detectImageType(bytes) {
  const b = bytes;
  if (b.length >= 3 && b[0] === 0xff && b[1] === 0xd8 && b[2] === 0xff) return 'image/jpeg';
  const png = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a];
  if (b.length >= 8 && png.every((v, i) => b[i] === v)) return 'image/png';
  const ascii = (from, to) => String.fromCharCode(...b.subarray(from, to));
  if (b.length >= 12 && ascii(0, 4) === 'RIFF' && ascii(8, 12) === 'WEBP') return 'image/webp';
  return null;
}

function json(body, status) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': 'application/json; charset=utf-8' },
  });
}

/** Devuelve el id del usuario de Supabase dueño del token, o null si no es válido. */
async function authenticate(request, env, fetchImpl) {
  const authorization = request.headers.get('authorization') ?? '';
  if (!/^Bearer \S+$/.test(authorization)) return null;
  const response = await fetchImpl(`${env.SUPABASE_URL}/auth/v1/user`, {
    headers: { authorization, apikey: env.SUPABASE_PUBLISHABLE_KEY },
  });
  if (!response.ok) return null;
  const user = await response.json().catch(() => null);
  return typeof user?.id === 'string' && UUID_RE.test(user.id) ? user.id : null;
}

async function upload(request, env, url, deps) {
  const kind = url.searchParams.get('kind');
  if (!KINDS.includes(kind)) return json({ error: 'invalid_kind' }, 400);

  const declaredLength = Number(request.headers.get('content-length') ?? 0);
  if (declaredLength > MAX_BYTES) return json({ error: 'too_large' }, 413);

  const userId = await authenticate(request, env, deps.fetchImpl);
  if (!userId) return json({ error: 'unauthorized' }, 401);

  const bytes = new Uint8Array(await request.arrayBuffer());
  if (bytes.length === 0) return json({ error: 'empty' }, 400);
  if (bytes.length > MAX_BYTES) return json({ error: 'too_large' }, 413);

  const contentType = detectImageType(bytes);
  if (!contentType) return json({ error: 'not_an_image' }, 415);

  const key = `${kind}/${userId}/${deps.randomUUID()}.${EXTENSIONS[contentType]}`;
  await env.MEDIA.put(key, bytes, {
    httpMetadata: { contentType, cacheControl: IMMUTABLE },
    customMetadata: { owner: userId },
  });
  return json({ key, url: `${url.origin}/media/${key}` }, 201);
}

async function serve(request, env, key) {
  const object = await env.MEDIA.get(key);
  if (!object) return json({ error: 'not_found' }, 404);
  const headers = new Headers({
    'content-type': object.httpMetadata?.contentType ?? 'application/octet-stream',
    'cache-control': IMMUTABLE,
    'x-content-type-options': 'nosniff',
  });
  if (object.httpEtag) headers.set('etag', object.httpEtag);
  return new Response(request.method === 'HEAD' ? null : object.body, { headers });
}

async function remove(request, env, key, deps) {
  const userId = await authenticate(request, env, deps.fetchImpl);
  if (!userId) return json({ error: 'unauthorized' }, 401);
  const owner = key.split('/')[1];
  if (owner !== userId) return json({ error: 'forbidden' }, 403);
  await env.MEDIA.delete(key);
  return new Response(null, { status: 204 });
}

/** Crea el manejador. `deps` permite reemplazar fetch y el generador de ids en los tests. */
export function createHandler(deps = {}) {
  const resolved = {
    fetchImpl: deps.fetchImpl ?? ((...args) => fetch(...args)),
    randomUUID: deps.randomUUID ?? (() => crypto.randomUUID()),
  };

  return async function handle(request, env) {
    const url = new URL(request.url);
    try {
      if (url.pathname === '/upload') {
        if (request.method !== 'POST') return json({ error: 'method_not_allowed' }, 405);
        return await upload(request, env, url, resolved);
      }
      if (url.pathname.startsWith('/media/')) {
        const key = url.pathname.slice('/media/'.length);
        if (!KEY_RE.test(key)) return json({ error: 'not_found' }, 404);
        if (request.method === 'GET' || request.method === 'HEAD') return await serve(request, env, key);
        if (request.method === 'DELETE') return await remove(request, env, key, resolved);
        return json({ error: 'method_not_allowed' }, 405);
      }
      return json({ error: 'not_found' }, 404);
    } catch (error) {
      console.error('Error en el Worker', error);
      return json({ error: 'internal' }, 500);
    }
  };
}

const handler = createHandler();

export default {
  fetch: (request, env) => handler(request, env),
};
