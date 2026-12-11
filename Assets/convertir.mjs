// Convierte los SVG de esta carpeta en VectorDrawable de Android. Uso: node Assets/convertir.mjs
import { readFileSync, writeFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

const iconos = {
  ic_map: 'mapa', ic_map_filled: 'mapa1',
  ic_search: 'busqueda', ic_search_filled: 'busqueda (1)',
  ic_heart: 'corazon', ic_heart_filled: 'corazon (1)',
  ic_business: 'negocio', ic_business_filled: 'negocio1',
  ic_paw: 'pata', ic_paw_filled: 'pata (1)',
  ic_profile: 'pefil', ic_profile_filled: 'pefil1',
  ic_shop: 'tienda', ic_shop_filled: 'tienda1',
  ic_vet: 'veterinaria', ic_vet_filled: 'veterinaria1',
}
const aqui = (r) => fileURLToPath(new URL(r, import.meta.url))
for (const [destino, origen] of Object.entries(iconos)) {
  const svg = readFileSync(aqui(`./${origen}.svg`), 'utf8')
  const [, , ancho, alto] = svg.match(/viewBox="([\d.\s]+)"/)[1].trim().split(/\s+/)
  const trazos = [...svg.matchAll(/<path[^>]*?\sd="([^"]+)"/g)].map((m) => m[1].replace(/\s+/g, ' '))
  for (const c of svg.matchAll(/<circle cx="([\d.]+)" cy="([\d.]+)" r="([\d.]+)"/g)) {
    const [x, y, r] = c.slice(1).map(Number)
    trazos.push(`M${x - r},${y}a${r},${r} 0 1,0 ${2 * r},0a${r},${r} 0 1,0 ${-2 * r},0z`)
  }
  writeFileSync(aqui(`../app/src/main/res/drawable/${destino}.xml`),
`<?xml version="1.0" encoding="utf-8"?>
<!-- Generado desde Assets/${origen}.svg con Assets/convertir.mjs -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="${ancho}"
    android:viewportHeight="${alto}">
${trazos.map((d) => `    <path
        android:fillColor="#FF000000"
        android:pathData="${d}" />`).join('\n')}
</vector>
`)
}
