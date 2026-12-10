// Arma los datos de prueba (D-032): seed_demo.sql + uploads.txt (clave R2 | archivo).
// Uso: node supabase/seed/build_seed.mjs <carpeta-imagenes>
// Todo lo de prueba usa ids "de000000-…" y celulares 6999xxxx: se borra con seed_demo_clean.sql.
// Las cuentas no tienen PIN: sirven para ver datos, no para iniciar sesión.
import { writeFileSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const images = process.argv[2] ?? 'seed-images';

let seq = 0;
const uuid = (n) => `de000000-0000-4000-8000-${String(n).padStart(12, '0')}`;
const nextId = () => uuid(1000 + ++seq);
const q = (s) => (s == null ? 'null' : `'${String(s).replaceAll("'", "''")}'`);

// Plaza 24 de Septiembre; 1 km ≈ 0.009° de latitud y ≈ 0.0094° de longitud acá.
const PLAZA = [-17.78357, -63.18214];
const at = (kmNorth, kmEast) => [
  +(PLAZA[0] + kmNorth * 0.009).toFixed(6),
  +(PLAZA[1] + kmEast * 0.0094).toFixed(6),
];

const uploads = [];
const photo = (kind, owner, file) => {
  const key = `${kind}/${owner}/${nextId()}.png`;
  uploads.push(`${key}|${join(images, file)}`);
  return key;
};

// ---------------------------------------------------------------- cuentas
const users = [];
const user = (n, first, last, phone, type) => {
  const id = uuid(n);
  users.push({ id, first, last, phone, type });
  return id;
};

const U = {
  carla: user(1, 'Carla', 'Rojas', '69990001', 'usuario'),
  marco: user(2, 'Marco', 'Vaca', '69990002', 'usuario'),
  lucia: user(3, 'Lucía', 'Suárez', '69990003', 'usuario'),
  diego: user(4, 'Diego', 'Justiniano', '69990004', 'usuario'),
  andrea: user(5, 'Andrea', 'Molina', '69990005', 'usuario'),
  jorge: user(6, 'Jorge', 'Paz', '69990006', 'usuario'),
  sofia: user(7, 'Sofía', 'Antelo', '69990007', 'usuario'),
  pablo: user(8, 'Pablo', 'Méndez', '69990008', 'usuario'),
};
const credits = { [U.carla]: 4, [U.marco]: 2, [U.lucia]: 6, [U.sofia]: 3, [U.pablo]: 1 };

// ---------------------------------------------------------------- negocios
const businesses = [];
const products = [];
let bn = 20;
function business({ owner: [first, last, phone], name, type, pos, status = 'verificado', reason, pro, phonePro,
  description, hours, accent, logo, cover, facebook, instagram, stock = [] }) {
  const owner = user(++bn, first, last, phone, 'negocio');
  const b = {
    id: uuid(500 + bn), owner, name, type, pos, status, reason, pro,
    proFields: pro ? {
      contact_phone: `+591${phonePro}`, description, opening_hours: hours, accent_color: accent,
      facebook_url: facebook, instagram_url: instagram,
      logo_key: photo('logo', owner, logo), cover_key: photo('cover', owner, cover),
    } : null,
  };
  businesses.push(b);
  for (const [pname, brand, price, img, available = true] of stock) {
    products.push({ business: b.id, name: pname, brand, price, available, photo: photo('product', owner, `product_${img}.png`) });
  }
  return b;
}

// Veterinarias gratis
business({ owner: ['Bruno', 'Áñez', '69990021'], name: 'Veterinaria San Roque', type: 'veterinaria', pos: at(0.9, -1.2) });
business({ owner: ['Gabriela', 'Rivero', '69990022'], name: 'Clínica Veterinaria El Cristo', type: 'veterinaria', pos: at(-0.4, -2.6) });
business({ owner: ['Hugo', 'Céspedes', '69990023'], name: 'Vet Patitas del Norte', type: 'veterinaria', pos: at(3.1, 0.6) });
business({ owner: ['Valeria', 'Chávez', '69990024'], name: 'Consultorio Veterinario Los Pozos', type: 'veterinaria', pos: at(-0.6, 1.9) });
// Tienda gratis
business({ owner: ['Ramiro', 'Saucedo', '69990025'], name: 'Pet Shop Mi Mascota', type: 'tienda', pos: at(-1.8, -0.7) });

// Veterinarias Pro (con stock y personalización)
business({
  owner: ['Mariana', 'Flores', '69990026'], name: 'Hospital Veterinario Santa Cruz', type: 'veterinaria', pos: at(1.6, 1.3),
  pro: 6, phonePro: '69990026', accent: 'verde', logo: 'logo_vet_2.png', cover: 'cover_2.png',
  description: 'Atención clínica y quirúrgica, laboratorio propio, rayos X y hospitalización. Más de 15 años cuidando a las mascotas de Santa Cruz.',
  hours: 'Lun a sáb 8:00–20:00 · Dom 9:00–13:00', facebook: 'https://facebook.com/hospitalvetscz',
  stock: [
    ['Vacuna séxtuple canina', 'Nobivac', 120, 'vacuna'],
    ['Vacuna antirrábica', 'Defensor', 60, 'vacuna'],
    ['Antipulgas pipeta perro 10–20 kg', 'Frontline', 95, 'antipulgas'],
    ['Alimento perro adulto 15 kg', 'Royal Canin', 780, 'alimento'],
    ['Alimento gato adulto 7,5 kg', 'Pro Plan', 520, 'alimento_gato'],
    ['Collar isabelino', null, 45, 'collar', false],
  ],
});
business({
  owner: ['Fernando', 'Ortiz', '69990027'], name: 'VetCare 24 Horas', type: 'veterinaria', pos: at(-1.1, -1.5),
  pro: 3, phonePro: '79990027', accent: 'azul', logo: 'logo_vet_3.png', cover: 'cover_3.png',
  description: 'Emergencias las 24 horas, todos los días. Consultas a domicilio en el centro.',
  hours: 'Abierto las 24 horas', instagram: 'https://instagram.com/vetcare24scz',
  stock: [
    ['Desparasitante interno', 'Drontal', 35, 'antipulgas'],
    ['Antipulgas comprimido', 'NexGard', 140, 'antipulgas'],
    ['Vacuna triple felina', 'Felocell', 110, 'vacuna'],
    ['Alimento cachorro 3 kg', 'Dog Chow', 150, 'alimento'],
    ['Cama acolchada mediana', null, 230, 'cama'],
  ],
});
business({
  owner: ['Paola', 'Gutiérrez', '69990028'], name: 'Clínica Mascotas Felices', type: 'veterinaria', pos: at(2.2, -2.0),
  pro: 12, phonePro: '69990028', accent: 'violeta', logo: 'logo_vet_4.png', cover: 'cover_4.png',
  description: 'Medicina preventiva, peluquería y baño medicado. Especialistas en gatos.',
  hours: 'Lun a vie 9:00–19:00 · Sáb 9:00–14:00',
  facebook: 'https://facebook.com/mascotasfelicesscz', instagram: 'https://instagram.com/mascotasfelicesscz',
  stock: [
    ['Alimento gato castrado 3 kg', 'Royal Canin', 330, 'alimento_gato'],
    ['Pelota de goma', 'Kong', 55, 'pelota'],
    ['Hueso de juguete', null, 30, 'juguete'],
    ['Antipulgas gato', 'Revolution', 120, 'antipulgas'],
    ['Collar antipulgas', 'Seresto', 260, 'collar'],
  ],
});
// Tienda Pro
business({
  owner: ['Ricardo', 'Lijerón', '69990029'], name: 'Mundo Animal Pet Store', type: 'tienda', pos: at(0.3, 2.9),
  pro: 6, phonePro: '79990029', accent: 'naranja', logo: 'logo_shop_1.png', cover: 'cover_1.png',
  description: 'Todo para tu mascota: alimentos, juguetes, camas y accesorios. Envíos en el día dentro del 4.º anillo.',
  hours: 'Lun a sáb 9:00–21:00',
  stock: [
    ['Alimento perro adulto 21 kg', 'Pedigree', 520, 'alimento'],
    ['Alimento gato 10 kg', 'Whiskas', 410, 'alimento_gato'],
    ['Cama grande', null, 350, 'cama'],
    ['Pelota con sonido', null, 25, 'pelota'],
    ['Hueso de nylon', 'Nylabone', 70, 'juguete'],
    ['Collar de cuero', null, 85, 'collar'],
  ],
});
// Para el panel admin: uno pendiente y uno rechazado
business({ owner: ['Esteban', 'Moreno', '69990030'], name: 'Veterinaria Nueva Esperanza', type: 'veterinaria', pos: at(-2.6, 2.4), status: 'pendiente' });
business({
  owner: ['Natalia', 'Aguilera', '69990031'], name: 'Tienda Rex', type: 'tienda', pos: at(2.8, 2.6), status: 'rechazado',
  reason: 'No encontramos el local en la dirección indicada.',
});

// ---------------------------------------------------------------- publicaciones
const posts = [];
const sightings = [];
const lost = (owner, name, species, img, pos, daysAgo, description) => {
  const p = { id: nextId(), owner, kind: 'perdida', species, name, pos, daysAgo, description,
    photo: photo('lost', owner, img) };
  posts.push(p);
  return p;
};
const adoption = (owner, name, species, img, pos, reason, age, description) => {
  const p = { id: nextId(), owner, kind: 'adopcion', species, name, pos, reason, age, description,
    photo: photo('adoption', owner, img) };
  posts.push(p);
  return p;
};

const max = lost(U.carla, 'Max', 'perro', 'pet_perro_1.png', at(0.4, -0.8), 2,
  'Golden mestizo, collar rojo con placa. Muy manso, responde a su nombre. Se escapó cerca del mercado.');
lost(U.marco, 'Luna', 'gato', 'pet_gato_3.png', at(-1.0, 0.5), 1, 'Gata gris con manchas blancas en el pecho. Es asustadiza.');
lost(U.lucia, 'Rocky', 'perro', 'pet_perro_2.png', at(1.9, -0.3), 5, 'Pitbull negro, tiene una cicatriz en la oreja izquierda.');
lost(U.diego, 'Michu', 'gato', 'pet_gato_5.png', at(-2.2, -1.9), 3, 'Gato naranja atigrado, castrado, con collar azul.');
lost(U.andrea, 'Toby', 'perro', 'pet_perro_3.png', at(0.8, 2.2), 7, 'Caniche blanco pequeño. Necesita medicación diaria.');
lost(U.jorge, 'Nala', 'gato', 'pet_gato_2.png', at(-0.2, -3.1), 0, 'Gata negra de ojos verdes, muy cariñosa.');

adoption(U.sofia, 'Canela', 'perro', 'pet_perro_5.png', at(1.2, 0.2), 'Nos mudamos a un departamento y no podemos tenerla.', '2 años',
  'Mestiza mediana, vacunada y esterilizada. Se lleva bien con niños.');
adoption(U.pablo, null, 'gato', 'pet_gato_4.png', at(-1.5, 1.2), 'Rescatamos una camada y buscamos hogar para los gatitos.', '2 meses',
  'Gatitos sanos y desparasitados. Se entregan con compromiso de castración.');
adoption(U.lucia, 'Copito', 'otro', 'pet_otro_1.png', at(2.5, -1.0), 'No tenemos tiempo para cuidarlo como merece.', '1 año',
  'Conejo blanco, tranquilo, acostumbrado a estar en casa.');
adoption(U.carla, 'Bruno', 'perro', 'pet_perro_4.png', at(-0.9, -2.2), 'Lo encontramos en la calle y no podemos quedarnos con él.', '4 años',
  'Perro grande, muy guardián y leal. Ideal para casa con patio.');
adoption(U.marco, 'Mía', 'gato', 'pet_gato_1.png', at(0.1, 1.5), 'Alergia en la familia.', '3 años',
  'Gata atigrada, castrada, usa arenero.');

sightings.push(
  { id: nextId(), post: max.id, author: U.sofia, pos: at(0.7, -1.1), hoursAgo: 20,
    comment: 'Lo vi caminando por la avenida, parecía buscar a alguien.', photo: photo('sighting', U.sofia, 'pet_perro_1.png') },
  { id: nextId(), post: max.id, author: U.pablo, pos: at(0.9, -1.4), hoursAgo: 6,
    comment: 'Estaba cerca de la veterinaria San Roque, le di agua.', photo: photo('sighting', U.pablo, 'pet_perro_1.png') },
);

// ---------------------------------------------------------------- SQL
const sql = [];
sql.push(`-- Datos de prueba de PatitaHub (D-032). Generado por build_seed.mjs: no editar a mano.
-- Idempotente: primero borra todo lo de prueba (ids de000000-…). Las fotos se suben aparte a R2.
begin;
delete from auth.users where id::text like 'de000000-%';
`);
sql.push('insert into auth.users (id, aud, role, email, raw_user_meta_data, created_at, updated_at) values');
sql.push(users.map((u, i) => `    (${q(u.id)}, 'authenticated', 'authenticated', '591${u.phone}@phone.patitahub.app', ` +
  `'${JSON.stringify({ first_name: u.first, last_name: u.last, phone: u.phone, account_type: u.type }).replaceAll("'", "''")}', ` +
  `now() - interval '${30 - i} days', now())`).join(',\n') + ';\n');

sql.push('-- Créditos (quedan en el historial como asignación del admin)');
for (const [id, amount] of Object.entries(credits)) {
  sql.push(`select public.grant_credits(${q(id)}, ${amount}, 'asignacion_admin', 'Datos de prueba', null);`);
}

sql.push('\n-- Negocios: se crean como el dueño los cargaría y después se verifican / pasan a Pro');
for (const b of businesses) {
  sql.push(`insert into public.businesses (id, owner_id, name, type, lat, lng) values ` +
    `(${q(b.id)}, ${q(b.owner)}, ${q(b.name)}, ${q(b.type)}, ${b.pos[0]}, ${b.pos[1]});`);
  if (b.status === 'verificado') {
    sql.push(`update public.businesses set status = 'verificado', verified_at = now() - interval '3 days'` +
      `${b.pro ? `, pro_until = now() + interval '${b.pro} months'` : ''} where id = ${q(b.id)};`);
  } else if (b.status === 'rechazado') {
    sql.push(`update public.businesses set status = 'rechazado', rejection_reason = ${q(b.reason)} where id = ${q(b.id)};`);
  }
  if (b.proFields) {
    const sets = Object.entries(b.proFields).filter(([, v]) => v != null).map(([k, v]) => `${k} = ${q(v)}`);
    sql.push(`update public.businesses set ${sets.join(', ')} where id = ${q(b.id)};`);
  }
}
sql.push('\n-- Stock de los negocios Pro');
sql.push('insert into public.products (business_id, name, brand, price_bs, photo_key, available) values');
sql.push(products.map((p) => `    (${q(p.business)}, ${q(p.name)}, ${q(p.brand)}, ${p.price}, ${q(p.photo)}, ${p.available})`).join(',\n') + ';\n');

sql.push('-- Mascotas perdidas y en adopción');
for (const p of posts) {
  sql.push(`insert into public.posts (id, owner_id, kind, species, pet_name, description, photo_key, lat, lng, lost_at, reason, approx_age) values ` +
    `(${q(p.id)}, ${q(p.owner)}, ${q(p.kind)}, ${q(p.species)}, ${q(p.name)}, ${q(p.description)}, ${q(p.photo)}, ` +
    `${p.pos[0]}, ${p.pos[1]}, ${p.kind === 'perdida' ? `now() - interval '${p.daysAgo} days 3 hours'` : 'null'}, ` +
    `${q(p.reason)}, ${q(p.age)});`);
}
sql.push('\n-- Avistamientos');
for (const s of sightings) {
  sql.push(`insert into public.sightings (id, post_id, author_id, photo_key, lat, lng, seen_at, comment) values ` +
    `(${q(s.id)}, ${q(s.post)}, ${q(s.author)}, ${q(s.photo)}, ${s.pos[0]}, ${s.pos[1]}, now() - interval '${s.hoursAgo} hours', ${q(s.comment)});`);
}
sql.push(`
select 'OK · datos de prueba: ' || (select count(*) from public.profiles where id::text like 'de000000-%') || ' cuentas, '
    || (select count(*) from public.businesses where id::text like 'de000000-%') || ' negocios, '
    || (select count(*) from public.posts where id::text like 'de000000-%') || ' publicaciones' as resultado;
commit;
`);

writeFileSync(join(here, 'seed_demo.sql'), sql.join('\n'));
writeFileSync(join(here, 'uploads.txt'), uploads.join('\n') + '\n');
console.log(`seed_demo.sql y uploads.txt (${uploads.length} fotos)`);
