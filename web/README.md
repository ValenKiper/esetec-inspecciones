# InspecTrack · Módulo web para supervisores

Web para que el supervisor trabaje desde la computadora, sobre el mismo Firebase que la app Android.

| Pantalla | Qué hace |
|---|---|
| **Trabajos realizados** | Todos los trabajos inspeccionados, con filtros de fecha (hoy, ayer, últimos 7 días, este mes o rango), inspector, veredicto, plazo y certificación. Detalle con resultado y fotos. Exporta a Excel lo filtrado. |
| **Inspectores y rutas** | Lista de inspectores con sus pendientes, vencidos y clientes ausentes. Al elegir uno se ven sus trabajos asignados (filtros por importancia, vencimiento y cliente ausente), se cambia la importancia y se le puede **armar la ruta** (1º, 2º…) en lista y mapa. La ruta del supervisor es obligatoria para el inspector hasta que el supervisor la cambie o la quite. |
| **Certificar** | *Diaria*: se eligen algunos o todos los realizados del día. *Cierre de período*: todos los realizados desde el día siguiente al último cierre hasta la fecha de cierre que elige el supervisor. Certifica (marca los trabajos) y descarga el Excel ordenado. |
| **Certificaciones** | Historial. Se puede volver a descargar el Excel o anular una certificación hecha por error. |

Solo entran usuarios con rol `SUPERVISOR` (en `usuarios/{uid}`).

## Stack

React + TypeScript + Vite, Tailwind CSS, Firebase JS SDK (Auth + Firestore), ExcelJS (el Excel se arma en el navegador), Google Maps JavaScript API. Se publica en Firebase Hosting.

## Configuración (una sola vez por proyecto de Firebase)

1. **Registrar la app web**: Consola de Firebase → Configuración del proyecto → *Tus apps* → *Agregar app* → Web. Copiar `apiKey` y `appId`.
2. Poner esos valores en `.env.production` (ya está cargado el de `inspectrack-513400`; no es secreto). Para desarrollo local se puede usar `.env.local` con el mismo formato que `.env.example`.
3. **Google Maps** (opcional, sin clave la web funciona sin mapa): en Google Cloud habilitar *Maps JavaScript API*, crear una clave restringida por *sitios web* a `https://<proyecto>.web.app/*`, `https://<proyecto>.firebaseapp.com/*` y `http://localhost:5173/*`, y ponerla en `VITE_GOOGLE_MAPS_API_KEY`. Para producción conviene crear un *Map ID* y ponerlo en `VITE_GOOGLE_MAPS_MAP_ID`.
4. En Authentication → Configuración → *Dominios autorizados*, verificar que esté el dominio donde se publica la web.

Al migrar al Firebase de ESETEC, solo cambian `.env.production` y `.firebaserc` (el id del proyecto).

## Desarrollo

```bash
cd web
npm install
npm run dev          # contra el Firebase configurado en .env.local
npm test             # tests (planilla Excel, filtros, fechas, ruta)
npm run typecheck
```

### Con emuladores y datos de prueba (sin tocar Firebase real)

Requiere Java 25 o superior.

```bash
npm run emulador      # terminal 1: Auth + Firestore locales, con firestore.rules
npm run sembrar       # terminal 2: carga supervisor, 3 inspectores y ~80 trabajos
npm run dev:emulador  # abre http://localhost:5173 — supervisor@demo.com / demo1234
```

## Publicar

Desde la raíz del repo (requiere `npm i -g firebase-tools` y `firebase login`):

```bash
cd web && npm run build && cd ..
firebase deploy --only hosting,firestore
```

`firestore` despliega `firestore.rules` y `firestore.indexes.json` (las mismas reglas que usa la app).

## Datos en Firestore que agrega la web

- `trabajos/{id}`: `ordenRuta`, `rutaDefinidaPor` (`SUPERVISOR`/`INSPECTOR`), `rutaActualizada` (compartidos con la app), `importancia` (`ALTA`/`MEDIA`/`BAJA`), y los de certificación `certificacionDiariaId`, `fechaCertificacionDiaria`, `certificacionMensualId`, `fechaCertificacionMensual` (solo los escribe el supervisor desde la web). Al guardar una ruta se limpia `clienteAusenteFecha` en sus paradas.
- `certificaciones/{id}`: `tipo` (`DIARIA`/`MENSUAL`), `desde`, `hasta`, `trabajoIds`, `cantidad`, `aprobados`, `rechazados`, `creadaPorId`, `creadaPorNombre`, `fecha`, `anulada` (+ quién y cuándo la anuló). No se borran.
- La fecha de realización de un trabajo es la del resultado (`resultados/{id}.fecha`).
