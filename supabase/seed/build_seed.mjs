// Arma los datos de prueba (D-032, D-038): seed_demo.sql + uploads.txt (clave R2 | archivo).
// Uso: node supabase/seed/build_seed.mjs <carpeta-imagenes>
// Todo lo de prueba usa ids "de000000-…" y celulares inventados 6000 00xx: se borra con seed_demo_clean.sql.
// Nombres de negocios, dueños y mascotas inventados; sin enlaces a redes para no apuntar a páginas reales.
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

const people = ['Camila Roca', 'Marcelo Vaca', 'Luciana Suárez', 'Diego Justiniano', 'Andrea Molina', 'Jorge Paz',
  'Sofía Antelo', 'Pablo Méndez', 'Daniela Cuéllar', 'Óscar Mamani', 'Fabiola Parada', 'Ronald Quispe'];
const U = Object.fromEntries(people.map((name, i) => {
  const [first, last] = name.split(' ');
  return [first.normalize('NFD').replace(/[^a-z]/gi, '').toLowerCase(),
    user(i + 1, first, last, `600000${String(i + 1).padStart(2, '0')}`, 'usuario')];
}));
const credits = { [U.camila]: 12, [U.marcelo]: 10, [U.luciana]: 15, [U.sofia]: 10, [U.pablo]: 20, [U.daniela]: 10 };

// ---------------------------------------------------------------- negocios
const businesses = [];
const products = [];
let bn = 20;
function business({ owner: ownerName, name, type, pos, status = 'verificado', reason, pro,
  description, hours, accent, logo, cover, stock = [] }) {
  const [first, last] = ownerName.split(' ');
  const phone = `600000${++bn}`;
  const owner = user(bn, first, last, phone, 'negocio');
  const b = {
    id: uuid(500 + bn), owner, name, type, pos, status, reason, pro,
    proFields: pro ? {
      contact_phone: `+591${phone}`, description, opening_hours: hours, accent_color: accent,
      logo_key: photo('logo', owner, logo), cover_key: photo('cover', owner, cover),
    } : null,
  };
  businesses.push(b);
  for (const [pname, brand, price, img, available = true] of stock) {
    products.push({ business: b.id, name: pname, brand, price, available, photo: photo('product', owner, `product_${img}.png`) });
  }
  return b;
}

const vet = 'veterinaria', shop = 'tienda';

// Plan gratis: solo nombre, tipo, ubicación y "Cómo llegar".
business({ owner: 'Bruno Áñez', name: 'Veterinaria El Trompillo', type: vet, pos: at(-1.9, 0.9) });
business({ owner: 'Gabriela Rivero', name: 'Consultorio Veterinario Dra. Rivero', type: vet, pos: at(-0.4, -2.6) });
business({ owner: 'Hugo Céspedes', name: 'Vet Barrio Norte', type: vet, pos: at(3.1, 0.6) });
business({ owner: 'Valeria Chávez', name: 'Veterinaria La Ramada', type: vet, pos: at(-1.0, -1.3) });
business({ owner: 'Édgar Condori', name: 'Veterinaria Villa Primero de Mayo', type: vet, pos: at(-1.4, 5.6) });
business({ owner: 'Ramiro Saucedo', name: 'Pet Shop Don Ramiro', type: shop, pos: at(-2.7, -1.6) });
business({ owner: 'Lizeth Choque', name: 'Forrajería y Mascotas Los Pozos', type: shop, pos: at(0.7, 0.9) });
business({ owner: 'Wálter Soliz', name: 'Acuario y Mascotas Equipetrol', type: shop, pos: at(1.7, -1.9) });

// Plan Pro: portada, logo, color, descripción, horario, contacto e inventario.
business({
  owner: 'Mariana Flores', name: 'Hospital Veterinario Toborochi', type: vet, pos: at(2.0, 1.4),
  pro: 3, accent: 'verde', logo: 'logo_vet_2.png', cover: 'cover_2.png',
  description: 'Clínica general, cirugía, laboratorio, rayos X y ecografía. Internación con control nocturno. Atendemos perros, gatos y conejos.',
  hours: 'Lun a sáb 8:00–20:00 · Dom 9:00–13:00',
  stock: [
    ['Vacuna séxtuple canina (incluye aplicación)', 'Nobivac', 120, 'vacuna'],
    ['Vacuna antirrábica (incluye aplicación)', 'Nobivac', 60, 'vacuna'],
    ['Vacuna triple felina (incluye aplicación)', 'Nobivac', 130, 'vacuna'],
    ['Antipulgas comprimido perro 10–25 kg', 'NexGard', 145, 'antipulgas'],
    ['Desparasitante interno, 1 comprimido', 'Drontal', 35, 'antipulgas'],
    ['Alimento renal perro 2 kg', 'Royal Canin', 295, 'alimento'],
    ['Alimento urinario gato 1,5 kg', 'Royal Canin', 260, 'alimento_gato'],
    ['Shampoo medicado con clorhexidina 250 ml', null, 75, 'shampoo'],
    ['Collar isabelino mediano', null, 45, 'collar', false],
  ],
});
business({
  owner: 'Fernando Ortiz', name: 'Urgencias Vet Segundo Anillo', type: vet, pos: at(-1.3, -0.4),
  pro: 1, accent: 'azul', logo: 'logo_vet_3.png', cover: 'cover_3.png',
  description: 'Emergencias las 24 horas, también feriados. Ambulancia para mascotas y consultas a domicilio dentro del cuarto anillo.',
  hours: 'Abierto las 24 horas, todos los días',
  stock: [
    ['Antipulgas pipeta perro 10–20 kg', 'Frontline', 95, 'antipulgas'],
    ['Antipulgas pipeta gato', 'Frontline', 85, 'antipulgas'],
    ['Suero oral para mascotas 500 ml', null, 28, 'antipulgas'],
    ['Vacuna antirrábica (incluye aplicación)', 'Defensor', 60, 'vacuna'],
    ['Alimento de recuperación, lata 195 g', 'Royal Canin', 42, 'plato'],
    ['Transportadora mediana', null, 280, 'transportadora'],
    ['Collar isabelino chico', null, 35, 'collar'],
  ],
});
business({
  owner: 'Paola Gutiérrez', name: 'Clínica Felina Siete Vidas', type: vet, pos: at(2.3, -2.4),
  pro: 6, accent: 'violeta', logo: 'logo_vet_4.png', cover: 'cover_4.png',
  description: 'Clínica dedicada a gatos: sala de espera sin perros, medicina preventiva, odontología y castraciones con turno.',
  hours: 'Lun a vie 9:00–19:00 · Sáb 9:00–14:00',
  stock: [
    ['Alimento gato castrado 3 kg', 'Royal Canin', 330, 'alimento_gato'],
    ['Alimento gatito 1,5 kg', 'Pro Plan', 165, 'alimento_gato'],
    ['Arena sanitaria aglomerante 10 kg', null, 95, 'arena'],
    ['Antipulgas gato 2,5–7,5 kg', 'Revolution', 120, 'antipulgas'],
    ['Pasta para bolas de pelo 70 g', null, 78, 'snack'],
    ['Transportadora para gato', null, 240, 'transportadora'],
    ['Pelota con cascabel', null, 12, 'pelota', false],
  ],
});
business({
  owner: 'Ricardo Lijerón', name: 'La Casa del Peludo', type: shop, pos: at(0.3, 2.9),
  pro: 3, accent: 'naranja', logo: 'logo_shop_1.png', cover: 'cover_1.png',
  description: 'Alimentos, camas, juguetes y accesorios. Entregas en el día dentro del cuarto anillo por compras desde Bs 150.',
  hours: 'Lun a sáb 9:00–21:00 · Dom 10:00–14:00',
  stock: [
    ['Alimento perro adulto 21 kg', 'Pedigree', 520, 'alimento'],
    ['Alimento perro adulto 15 kg', 'Dog Chow', 410, 'alimento'],
    ['Alimento cachorro 3 kg', 'Dog Chow', 115, 'alimento'],
    ['Alimento gato adulto 10 kg', 'Whiskas', 430, 'alimento_gato'],
    ['Arena sanitaria 4 kg', null, 42, 'arena'],
    ['Cama acolchada grande', null, 320, 'cama'],
    ['Pelota de goma resistente', 'Kong', 95, 'pelota'],
    ['Hueso de nylon', 'Nylabone', 70, 'juguete'],
    ['Collar de cuero regulable', null, 65, 'collar'],
    ['Correa de 1,5 m', null, 55, 'correa'],
    ['Plato de acero antideslizante', null, 48, 'plato'],
    ['Snacks dentales x7', 'Dentastix', 32, 'snack', false],
  ],
});
business({
  owner: 'Carolina Peña', name: 'Guau & Miau Pet Boutique', type: shop, pos: at(3.4, -1.1),
  pro: 1, accent: 'rosa', logo: 'logo_shop_5.png', cover: 'cover_5.png',
  description: 'Peluquería canina con turno, baño y corte de uñas. Ropa, camas y accesorios para razas chicas.',
  hours: 'Mar a dom 10:00–20:00',
  stock: [
    ['Baño y secado, raza chica', null, 70, 'shampoo'],
    ['Baño y corte, raza mediana', null, 130, 'shampoo'],
    ['Shampoo hipoalergénico 500 ml', null, 68, 'shampoo'],
    ['Cama redonda chica', null, 180, 'cama'],
    ['Collar con placa grabada', null, 60, 'collar'],
    ['Arnés con correa talla S', null, 110, 'correa'],
    ['Snacks naturales de pollo 100 g', null, 30, 'snack'],
  ],
});
business({
  owner: 'Iván Rocha', name: 'AgroMascotas Doble Vía', type: shop, pos: at(-3.6, -3.2),
  pro: 2, accent: 'turquesa', logo: 'logo_shop_6.png', cover: 'cover_6.png',
  description: 'Alimento por bolsa y por kilo a precio mayorista. También insumos para conejos y aves.',
  hours: 'Lun a sáb 7:30–18:30',
  stock: [
    ['Alimento perro adulto, por kilo', 'Podium', 16, 'alimento'],
    ['Alimento perro adulto 25 kg', 'Podium', 375, 'alimento'],
    ['Alimento gato, por kilo', 'Whiskas', 45, 'alimento_gato'],
    ['Alimento para conejo 2 kg', null, 38, 'snack'],
    ['Plato plástico doble', null, 25, 'plato'],
    ['Correa de cadena', null, 40, 'correa'],
    ['Antipulgas en polvo 100 g', null, 22, 'antipulgas'],
  ],
});

// Para el panel admin: dos pendientes de verificar y uno rechazado.
business({ owner: 'Esteban Moreno', name: 'Veterinaria Nueva Santa Cruz', type: vet, pos: at(-2.6, 2.4), status: 'pendiente' });
business({ owner: 'Ximena Ribera', name: 'Huellitas del Plan Tres Mil', type: shop, pos: at(-4.6, 4.3), status: 'pendiente' });
business({ owner: 'Natalia Aguilera', name: 'Tienda Rex', type: shop, pos: at(2.8, 2.6), status: 'rechazado',
  reason: 'No encontramos el local en la dirección indicada.' });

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

const max = lost(U.camila, 'Max', 'perro', 'pet_perro_1.png', at(0.4, -0.8), 2,
  'Mestizo marrón claro de orejas oscuras, tamaño mediano. Tiene collar rojo. Es manso y responde a su nombre. Salió asustado por los petardos.');
const nala = lost(U.jorge, 'Nala', 'gato', 'pet_gato_6.png', at(-0.2, -3.1), 1,
  'Gata negra de ojos verdes, esterilizada, con la punta de la oreja izquierda cortada. Muy cariñosa, se deja alzar.');
lost(U.luciana, 'Rocky', 'perro', 'pet_perro_2.png', at(1.9, -0.3), 5,
  'Labrador chocolate de 6 años, tiene una cicatriz en la pata trasera. Se salió cuando abrieron el garaje.');
lost(U.diego, 'Michi', 'gato', 'pet_gato_5.png', at(-2.2, -1.9), 3,
  'Gato naranja, castrado, con collar azul sin placa. Es asustadizo: si lo ven, por favor no lo corran y avísenme.');
lost(U.andrea, 'Coco', 'perro', 'pet_perro_3.png', at(0.8, 2.2), 6,
  'Perrito color crema, pequeño y ya mayor. Toma medicación diaria para el corazón. Es urgente encontrarlo.');
lost(U.oscar, 'Greta', 'perro', 'pet_perro_4.png', at(-1.6, 4.9), 0,
  'Perra gris de pelo corto, llevaba pañoleta amarilla. Se soltó de la correa durante el paseo.');
lost(U.fabiola, 'Pelusa', 'otro', 'pet_otro_2.png', at(3.0, -1.6), 1,
  'Coneja marrón, se escapó del patio. Le gusta esconderse debajo de los autos y entre las plantas.');
lost(U.ronald, 'Simón', 'gato', 'pet_gato_4.png', at(-3.3, 0.8), 8,
  'Gato gris de cola larga, 3 años. Salió de noche y no volvió. Los vecinos lo vieron cerca de la plazuela.');

adoption(U.sofia, 'Canela', 'perro', 'pet_perro_5.png', at(1.2, 0.2), 'Nos mudamos a un departamento donde no aceptan mascotas.', '2 años',
  'Mestiza mediana, vacunada y esterilizada. Se lleva bien con niños y con otros perros.');
adoption(U.pablo, null, 'gato', 'pet_gato_3.png', at(-1.5, 1.2), 'Rescatamos una camada y buscamos hogar para los gatitos.', '2 meses',
  'Tres gatitos sanos y desparasitados, ya comen solos y usan arenero. Se entregan con compromiso de castración.');
adoption(U.luciana, 'Copito', 'otro', 'pet_otro_1.png', at(2.5, -1.0), 'No tenemos tiempo para cuidarlo como merece.', '1 año',
  'Conejo blanco, tranquilo, acostumbrado a estar dentro de casa. Va con su jaula y bebedero.');
adoption(U.daniela, 'Bruno', 'perro', 'pet_perro_6.png', at(-0.9, -2.2), 'Lo encontramos en la calle y no podemos quedarnos con él.', '4 años aprox.',
  'Perro negro grande, guardián y leal. Ideal para casa con patio. Ya está vacunado contra la rabia.');
adoption(U.marcelo, 'Mía', 'gato', 'pet_gato_1.png', at(0.1, 1.5), 'Alergia en la familia.', '3 años',
  'Gata color canela, esterilizada y tranquila. Prefiere ser la única mascota de la casa.');
adoption(U.daniela, 'Kira', 'gato', 'pet_gato_2.png', at(-4.1, 2.7), 'Hogar temporal: su dueña falleció.', '5 años',
  'Gata marrón oscura, de carácter dulce. Se entrega con su transportadora y su arenero.');

sightings.push(
  { id: nextId(), post: max.id, author: U.sofia, pos: at(0.7, -1.1), hoursAgo: 20,
    comment: 'Lo vi caminando por la avenida, parecía buscar a alguien.', photo: photo('sighting', U.sofia, 'pet_perro_1.png') },
  { id: nextId(), post: max.id, author: U.pablo, pos: at(0.9, -1.4), hoursAgo: 6,
    comment: 'Estaba echado frente a una farmacia, le di agua pero se fue.', photo: photo('sighting', U.pablo, 'pet_perro_1.png') },
  { id: nextId(), post: nala.id, author: U.camila, pos: at(-0.5, -2.9), hoursAgo: 9,
    comment: 'Creo que es ella, estaba sobre un muro a dos cuadras.', photo: photo('sighting', U.camila, 'pet_gato_6.png') },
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
