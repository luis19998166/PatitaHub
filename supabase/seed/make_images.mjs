// Genera ilustraciones PNG simples para los datos de prueba (sin dependencias).
// Uso: node supabase/seed/make_images.mjs <carpeta-salida>
// Salen: pet_<especie>_<n>.png, product_<tipo>.png, logo_<vet|shop>_<n>.png, cover_<n>.png
import { writeFileSync, mkdirSync } from 'node:fs';
import { deflateSync } from 'node:zlib';
import { join } from 'node:path';

const out = process.argv[2] ?? 'seed-images';
mkdirSync(out, { recursive: true });

// ---------------------------------------------------------------- lienzo
function canvas(w, h) {
  const px = new Uint8Array(w * h * 3);
  const set = (x, y, [r, g, b], a = 1) => {
    if (x < 0 || y < 0 || x >= w || y >= h) return;
    const i = (y * w + x) * 3;
    px[i] = px[i] * (1 - a) + r * a;
    px[i + 1] = px[i + 1] * (1 - a) + g * a;
    px[i + 2] = px[i + 2] * (1 - a) + b * a;
  };
  const api = {
    w, h,
    gradient(c1, c2) {
      for (let y = 0; y < h; y++) {
        const t = y / (h - 1);
        const c = c1.map((v, k) => Math.round(v + (c2[k] - v) * t));
        for (let x = 0; x < w; x++) set(x, y, c);
      }
      return api;
    },
    // Elipse con borde suavizado.
    ellipse(cx, cy, rx, ry, color, alpha = 1, rot = 0) {
      const R = Math.max(rx, ry) + 2;
      const cos = Math.cos(rot), sin = Math.sin(rot);
      for (let y = Math.floor(cy - R); y <= cy + R; y++) {
        for (let x = Math.floor(cx - R); x <= cx + R; x++) {
          const dx = x - cx, dy = y - cy;
          const u = (dx * cos + dy * sin) / rx, v = (-dx * sin + dy * cos) / ry;
          const d = Math.sqrt(u * u + v * v);
          const edge = (1 - d) * Math.min(rx, ry);
          if (edge > 0) set(x, y, color, alpha * Math.min(1, edge));
        }
      }
      return api;
    },
    rect(x0, y0, x1, y1, color, radius = 0, alpha = 1) {
      for (let y = Math.floor(y0); y < y1; y++) {
        for (let x = Math.floor(x0); x < x1; x++) {
          const qx = Math.max(x0 + radius - x, 0, x - (x1 - radius));
          const qy = Math.max(y0 + radius - y, 0, y - (y1 - radius));
          const d = Math.sqrt(qx * qx + qy * qy);
          if (d <= radius) set(x, y, color, alpha * Math.min(1, radius - d + 0.5 || 1));
        }
      }
      return api;
    },
    png() {
      const raw = Buffer.alloc((w * 3 + 1) * h);
      for (let y = 0; y < h; y++) {
        raw[y * (w * 3 + 1)] = 0;
        Buffer.from(px.buffer, y * w * 3, w * 3).copy(raw, y * (w * 3 + 1) + 1);
      }
      const chunk = (type, data) => {
        const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
        const td = Buffer.concat([Buffer.from(type), data]);
        const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(td) >>> 0);
        return Buffer.concat([len, td, crc]);
      };
      const ihdr = Buffer.alloc(13);
      ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4);
      ihdr[8] = 8; ihdr[9] = 2; // 8 bits, RGB
      return Buffer.concat([
        Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
        chunk('IHDR', ihdr), chunk('IDAT', deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0)),
      ]);
    },
  };
  return api;
}

const CRC = new Int32Array(256).map((_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c;
});
function crc32(buf) {
  let c = -1;
  for (const b of buf) c = CRC[(c ^ b) & 0xff] ^ (c >>> 8);
  return c ^ -1;
}

const save = (name, c) => writeFileSync(join(out, name), c.png());
const shade = (c, f) => c.map((v) => Math.max(0, Math.min(255, Math.round(v * f))));
const WHITE = [255, 255, 255], DARK = [40, 32, 28];

// ---------------------------------------------------------------- mascotas
function dog(fur, bg) {
  const c = canvas(640, 640).gradient(bg, shade(bg, 0.8));
  c.ellipse(320, 560, 230, 150, shade(fur, 0.9));            // cuerpo
  c.ellipse(175, 250, 70, 140, shade(fur, 0.7), 1, 0.35);     // orejas
  c.ellipse(465, 250, 70, 140, shade(fur, 0.7), 1, -0.35);
  c.ellipse(320, 300, 170, 160, fur);                         // cabeza
  c.ellipse(320, 375, 95, 70, shade(fur, 1.25));              // hocico
  c.ellipse(255, 270, 22, 26, DARK).ellipse(385, 270, 22, 26, DARK);
  c.ellipse(262, 262, 7, 7, WHITE).ellipse(392, 262, 7, 7, WHITE);
  c.ellipse(320, 345, 32, 22, DARK);                          // nariz
  c.ellipse(320, 410, 26, 18, [214, 92, 110]);                // lengua
  return c;
}
function cat(fur, bg) {
  const c = canvas(640, 640).gradient(bg, shade(bg, 0.8));
  c.ellipse(320, 570, 210, 140, shade(fur, 0.9));
  c.ellipse(190, 170, 55, 95, fur, 1, -0.45).ellipse(450, 170, 55, 95, fur, 1, 0.45); // orejas
  c.ellipse(195, 185, 25, 50, [235, 160, 170], 1, -0.45).ellipse(445, 185, 25, 50, [235, 160, 170], 1, 0.45);
  c.ellipse(320, 310, 175, 150, fur);
  c.ellipse(255, 290, 26, 30, [120, 190, 90]).ellipse(385, 290, 26, 30, [120, 190, 90]);
  c.ellipse(255, 290, 8, 26, DARK).ellipse(385, 290, 8, 26, DARK);
  c.ellipse(320, 360, 18, 12, [225, 120, 140]);
  for (const [x0, x1] of [[140, 270], [370, 500]]) for (const dy of [-12, 10]) c.rect(x0, 366 + dy, x1, 370 + dy, [250, 250, 250], 0, 0.7);
  return c;
}
function rabbit(fur, bg) {
  const c = canvas(640, 640).gradient(bg, shade(bg, 0.8));
  c.ellipse(320, 560, 200, 140, fur);
  c.ellipse(260, 140, 45, 130, fur, 1, -0.15).ellipse(380, 140, 45, 130, fur, 1, 0.15);
  c.ellipse(262, 150, 20, 95, [240, 180, 190], 1, -0.15).ellipse(378, 150, 20, 95, [240, 180, 190], 1, 0.15);
  c.ellipse(320, 340, 150, 135, fur);
  c.ellipse(265, 320, 20, 24, DARK).ellipse(375, 320, 20, 24, DARK);
  c.ellipse(320, 380, 16, 12, [225, 120, 140]);
  return c;
}

const FURS = [[196, 140, 82], [70, 52, 42], [232, 214, 180], [150, 150, 155], [225, 150, 70], [30, 30, 32]];
const BGS = [[180, 220, 235], [205, 232, 200], [245, 222, 190], [225, 210, 240], [250, 235, 180], [200, 225, 225]];
FURS.forEach((f, i) => save(`pet_perro_${i + 1}.png`, dog(f, BGS[i])));
FURS.forEach((f, i) => save(`pet_gato_${i + 1}.png`, cat(f, BGS[(i + 2) % BGS.length])));
[[240, 240, 240], [160, 120, 90]].forEach((f, i) => save(`pet_otro_${i + 1}.png`, rabbit(f, BGS[(i + 4) % BGS.length])));

// ---------------------------------------------------------------- productos
function product(kind) {
  const c = canvas(600, 600).gradient([250, 248, 244], [232, 228, 222]);
  c.ellipse(300, 520, 200, 30, [0, 0, 0], 0.12);
  switch (kind) {
    case 'alimento': // bolsa
      c.rect(160, 120, 440, 510, [214, 120, 50], 30).rect(160, 120, 440, 170, [170, 90, 35], 20);
      c.ellipse(300, 330, 90, 90, WHITE).ellipse(300, 330, 60, 45, [214, 120, 50]);
      break;
    case 'alimento_gato':
      c.rect(160, 120, 440, 510, [90, 120, 200], 30).rect(160, 120, 440, 170, [60, 85, 160], 20);
      c.ellipse(300, 330, 90, 90, WHITE).ellipse(300, 330, 60, 45, [90, 120, 200]);
      break;
    case 'antipulgas': // frasco
      c.rect(240, 110, 360, 170, [60, 60, 70], 10).rect(190, 160, 410, 510, [60, 170, 140], 40);
      c.rect(220, 280, 380, 400, WHITE, 16).rect(285, 300, 315, 380, [210, 60, 60]).rect(260, 325, 340, 355, [210, 60, 60]);
      break;
    case 'collar':
      c.ellipse(300, 300, 190, 190, [200, 50, 60]).ellipse(300, 300, 150, 150, [250, 248, 244]);
      c.ellipse(300, 495, 40, 40, [230, 190, 60]);
      break;
    case 'juguete': // hueso
      c.rect(190, 260, 410, 340, [235, 225, 205], 30);
      for (const [x, y] of [[180, 255], [180, 345], [420, 255], [420, 345]]) c.ellipse(x, y, 55, 55, [235, 225, 205]);
      break;
    case 'pelota':
      c.ellipse(300, 300, 170, 170, [120, 200, 70]).rect(130, 285, 470, 315, WHITE, 10, 0.9);
      break;
    case 'cama':
      c.ellipse(300, 380, 240, 120, [120, 90, 150]).ellipse(300, 360, 180, 80, [170, 140, 200]);
      break;
    case 'arena': // bolsa de arena sanitaria
      c.rect(170, 150, 430, 510, [96, 160, 190], 24).rect(170, 150, 430, 205, [60, 115, 145], 18);
      c.rect(205, 260, 395, 420, WHITE, 18);
      for (let k = 0; k < 24; k++) c.ellipse(228 + (k % 6) * 29, 292 + Math.floor(k / 6) * 32, 8, 7, [150, 170, 180]);
      break;
    case 'shampoo':
      c.rect(265, 90, 335, 130, [70, 70, 80], 8).rect(280, 125, 320, 170, [90, 90, 100], 4);
      c.rect(205, 165, 395, 512, [235, 140, 175], 46).rect(230, 270, 370, 420, WHITE, 18);
      c.ellipse(275, 335, 26, 26, [150, 210, 240]).ellipse(322, 362, 18, 18, [150, 210, 240]).ellipse(318, 312, 13, 13, [150, 210, 240]);
      break;
    case 'plato':
      c.ellipse(300, 430, 220, 90, [150, 158, 168]).ellipse(300, 375, 180, 62, [205, 212, 220]);
      c.ellipse(300, 385, 150, 46, [140, 90, 50]);
      for (let k = 0; k < 14; k++) c.ellipse(190 + (k % 7) * 37, 368 + (k % 3) * 14, 17, 13, [176, 118, 66]);
      break;
    case 'transportadora':
      c.rect(265, 130, 335, 160, [60, 70, 85], 10);
      c.rect(120, 155, 480, 500, [90, 130, 175], 44).rect(120, 318, 480, 338, [60, 95, 135]);
      c.rect(200, 215, 400, 455, [38, 48, 60], 20);
      for (let x = 222; x <= 378; x += 31) c.rect(x, 215, x + 7, 455, [205, 212, 220]);
      break;
    case 'correa':
      c.ellipse(300, 300, 180, 150, [40, 120, 190]).ellipse(300, 300, 156, 126, [246, 243, 238]);
      c.rect(410, 330, 440, 500, [40, 120, 190], 12).ellipse(425, 500, 24, 30, [190, 195, 200]).ellipse(425, 500, 12, 17, [246, 243, 238]);
      break;
    case 'snack':
      c.rect(180, 130, 420, 510, [190, 60, 60], 22).rect(180, 130, 420, 172, [140, 35, 40], 14);
      c.ellipse(300, 335, 88, 88, WHITE).rect(258, 322, 342, 348, [176, 118, 66], 12);
      for (const [x, y] of [[258, 320], [258, 350], [342, 320], [342, 350]]) c.ellipse(x, y, 18, 18, [176, 118, 66]);
      break;
    case 'vacuna': // jeringa
      c.rect(150, 270, 430, 330, [200, 220, 240], 12).rect(430, 285, 520, 315, [120, 120, 130], 6);
      c.rect(110, 260, 150, 340, [90, 120, 200], 8).rect(180, 280, 300, 320, [80, 160, 220], 6);
      break;
  }
  return c;
}
for (const k of ['alimento', 'alimento_gato', 'antipulgas', 'collar', 'juguete', 'pelota', 'cama', 'vacuna',
  'arena', 'shampoo', 'plato', 'transportadora', 'correa', 'snack']) {
  save(`product_${k}.png`, product(k));
}

// ---------------------------------------------------------------- logos y portadas
const ACCENTS = [[230, 120, 40], [40, 140, 100], [50, 110, 200], [130, 80, 180], [215, 80, 130], [30, 150, 160]];
ACCENTS.forEach((a, i) => {
  const vet = canvas(512, 512).gradient(WHITE, [240, 240, 240]);
  vet.ellipse(256, 256, 230, 230, a).rect(206, 116, 306, 396, WHITE, 18).rect(116, 206, 396, 306, WHITE, 18);
  save(`logo_vet_${i + 1}.png`, vet);
  const shop = canvas(512, 512).gradient(WHITE, [240, 240, 240]);
  shop.ellipse(256, 256, 230, 230, a);
  shop.ellipse(256, 300, 70, 60, WHITE);
  for (const [x, y] of [[166, 200], [226, 150], [286, 150], [346, 200]]) shop.ellipse(x, y, 32, 40, WHITE);
  save(`logo_shop_${i + 1}.png`, shop);
  const cover = canvas(1200, 500).gradient(shade(a, 1.15), shade(a, 0.75));
  for (let k = 0; k < 14; k++) {
    const x = 80 + ((k * 173) % 1100), y = 60 + ((k * 97) % 400), s = 0.6 + (k % 3) * 0.25;
    cover.ellipse(x, y + 25 * s, 38 * s, 32 * s, WHITE, 0.25);
    for (const [dx, dy] of [[-35, -20], [-12, -42], [12, -42], [35, -20]]) cover.ellipse(x + dx * s, y + dy * s, 13 * s, 16 * s, WHITE, 0.25);
  }
  save(`cover_${i + 1}.png`, cover);
});

console.log('Imágenes generadas en', out);
