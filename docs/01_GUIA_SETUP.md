# 01 · Guía de setup — PatitaHub (Windows)

> Objetivo: dejar el proyecto creado, en Git, abierto en Android Studio y conectado a Claude,
> más las cuentas de Supabase y Cloudflare listas. Tiempo estimado: 30–40 min.
> Los nombres exactos de los menús web pueden variar un poco; la idea es la misma.

---

## Parte A — Proyecto Android

### A1. Crear el proyecto
1. Android Studio → **File › New › New Project…**
2. Plantilla: **Phone and Tablet › Empty Activity** (la del ícono de Compose, NO "Empty Views Activity").
3. Completar:

| Campo | Valor |
|---|---|
| Name | `PatitaHub` |
| Package name | `com.patitahub.app` |
| Save location | `C:\Dev\PatitaHub` (sin espacios, fuera de OneDrive/Escritorio) |
| Minimum SDK | **API 26 — Android 8.0 (Oreo)** |
| Build configuration language | **Kotlin DSL (build.gradle.kts)** |

4. **Finish** y esperar a que termine el *Gradle sync* (barra inferior). La primera vez tarda.

### A2. Crear el emulador y probar
1. **Tools › Device Manager › + (Create Virtual Device)**.
2. Elegir **Pixel 8** (o similar) → imagen del sistema con **Google APIs**, la API más reciente que ofrezca → Finish.
3. Botón ▶ **Run 'app'**. Tiene que aparecer "Hello Android!". Si aparece, el entorno está OK.

### A3. Subir a GitHub
En Android Studio abrir **Terminal** (abajo) y ejecutar:

```bash
git init
git branch -M main
git remote add origin https://github.com/luis19998166/PatitaHub.git
```

- **Si el repo en GitHub ya tiene archivos** (README, licencia…):
  ```bash
  git pull origin main --allow-unrelated-histories
  ```
- **Si el repo está vacío**, saltar ese paso.

Luego:
```bash
git add .
git commit -m "chore: proyecto base Android (Compose, minSdk 26)"
git push -u origin main
```

> `local.properties` ya está en el `.gitignore` que genera Android Studio. Ahí vamos a guardar las
> claves; **nunca** se sube a Git.

### A4. Conectar la carpeta a Claude
Avisame en el chat la ruta (ej. `C:\Dev\PatitaHub`). Yo te envío una solicitud de acceso y vos la
aprobás. (Alternativa: en la app de escritorio de Claude, menú **+ › Add folder** y elegir la carpeta.)
Desde ese momento puedo leer y escribir el código directo en tu proyecto.

---

## Parte B — Supabase (base de datos + login)

### B1. Crear el proyecto
1. Entrar a <https://supabase.com> → **Start your project** → registrarse (con GitHub es lo más rápido).
2. **New project**:
   - Name: `patitahub`
   - Database password: generar una fuerte y **guardarla en tu gestor de contraseñas** (no la pegues en el chat).
   - Region: **South America (São Paulo)** (la más cercana a Bolivia).
3. Esperar ~2 min a que se cree.

### B2. Configurar el login
Ir a **Authentication › Sign In / Providers**:
1. **Email**: dejarlo **habilitado** y **desactivar "Confirm email"**.
   (Por dentro usamos un email técnico derivado del número de celular — ver `DECISIONES.md` D-004.)
2. **Phone**: dejarlo **deshabilitado** por ahora (es el que necesita SMS pagos).
3. Si existe la opción **"Allow new users to sign up"**, dejarla activada.

### B3. Copiar las claves públicas
Ir a **Project Settings › API** (o **API Keys**) y copiar a un bloc de notas:
- **Project URL** → `https://xxxx.supabase.co`
- **anon / publishable key**

Las vamos a poner en `local.properties` cuando arranquemos el desarrollo.
⚠️ La **service_role / secret key** NO se usa en la app y **no se comparte** con nadie (tampoco en este chat).

### B4. Base de datos
No hace falta crear tablas a mano. Yo escribo los scripts SQL (migraciones) dentro del repo en
`supabase/migrations/`, y vos los pegás en **SQL Editor › New query › Run**. Cada script queda documentado.

---

## Parte C — Cloudflare R2 (fotos)

### C1. Crear el bucket
1. <https://dash.cloudflare.com> → menú **R2 Object Storage**.
2. Si es la primera vez, activar R2 (Cloudflare puede pedir un medio de pago aunque el plan gratis
   cubre 10 GB/mes; no se cobra si no te pasás).
3. **Create bucket** → nombre: `patitahub-media` → ubicación: automática → Create.
4. **No** activar acceso público: las fotos se sirven a través de un Worker (ver D-006).

### C2. Instalar las herramientas para el Worker
1. Instalar **Node.js LTS** desde <https://nodejs.org> (si no lo tenés: `node -v` en una terminal para verificar).
2. En una terminal (PowerShell):
   ```powershell
   npx wrangler login
   ```
   Se abre el navegador → **Allow**. Con eso tu PC queda autorizada a desplegar Workers.

El código del Worker lo escribo yo en `worker/` dentro del repo y lo desplegás con un comando.

---

## Checklist final

- [ ] Proyecto creado en `C:\Dev\PatitaHub` y corre "Hello Android!" en el emulador
- [ ] Primer commit subido a GitHub
- [ ] Carpeta conectada a Claude
- [ ] Proyecto Supabase creado, Email habilitado sin confirmación, URL + anon key guardadas
- [ ] Bucket R2 `patitahub-media` creado
- [ ] Node.js instalado y `npx wrangler login` hecho

Cuando esté todo, avisá y arranco la Fase 1 (ver `ROADMAP.md`).
