// Tests del Worker sin dependencias: `node --test` (Node 18+).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createHandler, detectImageType, MAX_BYTES } from '../src/index.js';

const USER_A = '00000000-0000-0000-0000-00000000000a';
const USER_B = '00000000-0000-0000-0000-00000000000b';
const FIXED_ID = '11111111-2222-3333-4444-555555555555';
const BASE = 'https://media.test';

const JPEG = new Uint8Array([0xff, 0xd8, 0xff, 0xe0, 1, 2, 3, 4]);
const PNG = new Uint8Array([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0]);
const WEBP = new TextEncoder().encode('RIFF\0\0\0\0WEBPVP8 ');

/** Bucket R2 falso en memoria. */
function fakeBucket() {
  const store = new Map();
  return {
    store,
    async put(key, bytes, options) { store.set(key, { bytes, ...options }); },
    async get(key) {
      const item = store.get(key);
      return item ? { body: item.bytes, httpMetadata: item.httpMetadata, httpEtag: '"etag"' } : null;
    },
    async delete(key) { store.delete(key); },
  };
}

/** Supabase falso: "token-a" -> USER_A, "token-b" -> USER_B; el resto es inválido. */
function fakeSupabaseFetch(calls = []) {
  return async (url, init) => {
    calls.push({ url, init });
    const token = init.headers.authorization.replace('Bearer ', '');
    const id = { 'token-a': USER_A, 'token-b': USER_B }[token];
    return id
      ? new Response(JSON.stringify({ id }), { status: 200 })
      : new Response('{"msg":"invalid JWT"}', { status: 401 });
  };
}

function setup() {
  const env = { SUPABASE_URL: 'https://proj.supabase.co', SUPABASE_PUBLISHABLE_KEY: 'pk', MEDIA: fakeBucket() };
  const calls = [];
  const handle = createHandler({ fetchImpl: fakeSupabaseFetch(calls), randomUUID: () => FIXED_ID });
  return { env, calls, handle };
}

const uploadRequest = (body, { kind = 'pet', token = 'token-a' } = {}) =>
  new Request(`${BASE}/upload?kind=${kind}`, {
    method: 'POST',
    headers: token ? { authorization: `Bearer ${token}` } : {},
    body,
  });

test('detecta JPEG, PNG y WebP por sus bytes', () => {
  assert.equal(detectImageType(JPEG), 'image/jpeg');
  assert.equal(detectImageType(PNG), 'image/png');
  assert.equal(detectImageType(WEBP), 'image/webp');
  assert.equal(detectImageType(new TextEncoder().encode('<svg></svg>')), null);
  assert.equal(detectImageType(new Uint8Array()), null);
});

test('subida correcta guarda en R2 con clave del dueño', async () => {
  const { env, calls, handle } = setup();
  const res = await handle(uploadRequest(JPEG), env);
  assert.equal(res.status, 201);

  const body = await res.json();
  const key = `pet/${USER_A}/${FIXED_ID}.jpg`;
  assert.deepEqual(body, { key, url: `${BASE}/media/${key}` });

  const stored = env.MEDIA.store.get(key);
  assert.equal(stored.httpMetadata.contentType, 'image/jpeg');
  assert.equal(stored.customMetadata.owner, USER_A);

  assert.equal(calls[0].url, 'https://proj.supabase.co/auth/v1/user');
  assert.equal(calls[0].init.headers.apikey, 'pk');
});

test('la extensión sale del contenido real, no del Content-Type declarado', async () => {
  const { env, handle } = setup();
  const req = new Request(`${BASE}/upload?kind=logo`, {
    method: 'POST',
    headers: { authorization: 'Bearer token-a', 'content-type': 'image/jpeg' },
    body: PNG,
  });
  const { key } = await (await handle(req, env)).json();
  assert.match(key, /^logo\/.+\.png$/);
});

test('sin token o con token inválido: 401 y no guarda nada', async () => {
  const { env, handle } = setup();
  assert.equal((await handle(uploadRequest(JPEG, { token: null }), env)).status, 401);
  assert.equal((await handle(uploadRequest(JPEG, { token: 'falso' }), env)).status, 401);
  assert.equal(env.MEDIA.store.size, 0);
});

test('tipo de foto desconocido: 400', async () => {
  const { env, handle } = setup();
  assert.equal((await handle(uploadRequest(JPEG, { kind: 'otra' }), env)).status, 400);
});

test('archivo que no es imagen: 415', async () => {
  const { env, handle } = setup();
  const res = await handle(uploadRequest(new TextEncoder().encode('hola')), env);
  assert.equal(res.status, 415);
});

test('archivo vacío: 400', async () => {
  const { env, handle } = setup();
  assert.equal((await handle(uploadRequest(new Uint8Array()), env)).status, 400);
});

test('archivo demasiado grande: 413', async () => {
  const { env, handle } = setup();
  const big = new Uint8Array(MAX_BYTES + 1);
  big.set(JPEG);
  assert.equal((await handle(uploadRequest(big), env)).status, 413);
});

test('GET sirve la foto con su tipo y caché larga', async () => {
  const { env, handle } = setup();
  const { key } = await (await handle(uploadRequest(JPEG), env)).json();
  const res = await handle(new Request(`${BASE}/media/${key}`), env);
  assert.equal(res.status, 200);
  assert.equal(res.headers.get('content-type'), 'image/jpeg');
  assert.match(res.headers.get('cache-control'), /immutable/);
  assert.deepEqual(new Uint8Array(await res.arrayBuffer()), JPEG);
});

test('GET de una foto inexistente o con clave rara: 404', async () => {
  const { env, handle } = setup();
  assert.equal((await handle(new Request(`${BASE}/media/pet/${USER_A}/${FIXED_ID}.jpg`), env)).status, 404);
  assert.equal((await handle(new Request(`${BASE}/media/..%2Fsecreto`), env)).status, 404);
  assert.equal((await handle(new Request(`${BASE}/media/pet/${USER_A}/x.jpg`), env)).status, 404);
});

test('DELETE: solo el dueño puede borrar', async () => {
  const { env, handle } = setup();
  const { key } = await (await handle(uploadRequest(JPEG), env)).json();
  const del = (token) => new Request(`${BASE}/media/${key}`, {
    method: 'DELETE',
    headers: token ? { authorization: `Bearer ${token}` } : {},
  });

  assert.equal((await handle(del(null), env)).status, 401);
  assert.equal((await handle(del('token-b'), env)).status, 403);
  assert.ok(env.MEDIA.store.has(key));

  assert.equal((await handle(del('token-a'), env)).status, 204);
  assert.ok(!env.MEDIA.store.has(key));
});

test('métodos y rutas no válidos', async () => {
  const { env, handle } = setup();
  assert.equal((await handle(new Request(`${BASE}/upload`), env)).status, 405);
  assert.equal((await handle(new Request(`${BASE}/`), env)).status, 404);
});

test('si R2 falla responde 500 sin filtrar detalles', async () => {
  const { env, handle } = setup();
  env.MEDIA.put = async () => { throw new Error('R2 caído'); };
  const original = console.error;
  console.error = () => {};
  try {
    const res = await handle(uploadRequest(JPEG), env);
    assert.equal(res.status, 500);
    assert.deepEqual(await res.json(), { error: 'internal' });
  } finally {
    console.error = original;
  }
});
