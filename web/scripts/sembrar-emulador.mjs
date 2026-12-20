// Carga datos de prueba en los emuladores de Firebase (NUNCA en producción).
// Uso: npm run emulador (en otra terminal) y después npm run sembrar.
import { initializeApp } from 'firebase-admin/app'
import { getAuth } from 'firebase-admin/auth'
import { getFirestore, Timestamp } from 'firebase-admin/firestore'

if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
  console.error('Este script solo corre contra los emuladores (faltan FIRESTORE_EMULATOR_HOST / FIREBASE_AUTH_EMULATOR_HOST).')
  process.exit(1)
}

initializeApp({ projectId: 'inspectrack-513400' })
const auth = getAuth()
const db = getFirestore()

const usuarios = [
  { email: 'supervisor@demo.com', nombre: 'Laura Supervisor', rol: 'SUPERVISOR', zona: 'CAPITAL' },
  { email: 'inspector@demo.com', nombre: 'Carlos Méndez', rol: 'INSPECTOR', zona: 'CAPITAL' },
  { email: 'inspector2@demo.com', nombre: 'Ana Gómez', rol: 'INSPECTOR', zona: 'PROVINCIA' },
  { email: 'inspector3@demo.com', nombre: 'Jorge Ruiz', rol: 'INSPECTOR', zona: 'CAPITAL' },
  { email: 'dibujante@demo.com', nombre: 'Pablo Dibujante', rol: 'DIBUJANTE', zona: 'CAPITAL' },
]
const uids = {}
for (const u of usuarios) {
  let user
  try {
    user = await auth.getUserByEmail(u.email)
  } catch {
    user = await auth.createUser({ email: u.email, password: 'demo1234', displayName: u.nombre })
  }
  uids[u.email] = user.uid
  await db.doc(`usuarios/${user.uid}`).set({ nombre: u.nombre, rol: u.rol, zona: u.zona, email: u.email })
}

const inspectores = ['inspector@demo.com', 'inspector2@demo.com', 'inspector3@demo.com'].map((e) => uids[e])
const calles = ['Av. Corrientes', 'Av. Santa Fe', 'Av. Rivadavia', 'Av. Cabildo', 'Av. Belgrano', 'Av. San Juan', 'Av. Callao', 'Av. Córdoba', 'Av. Pueyrredón', 'Av. La Plata']
const tipos = ['Inspección de medidor', 'Conexión nueva', 'Reinspección', 'Cambio de titularidad', 'Aumento de potencia']
const ahora = new Date()
const h = (n) => new Date(ahora.getTime() + n * 3600_000)
let pit = 4100000
const batch = db.batch()

function trabajo(i, extra) {
  const id = `T${pit}`
  const t = {
    nroPit: String(pit++),
    pitOrigen: null,
    servicio: i % 2 ? 'Edenor' : 'Edesur',
    tipoPedido: tipos[i % tipos.length],
    direccion: `${calles[i % calles.length]} ${1000 + ((i * 137) % 4000)}`,
    entreCalles: 'Entre calle A y calle B',
    partido: 'CABA',
    cliente: `Cliente ${i + 1}`,
    nroCliente: String(70000 + i),
    telefonos: ['11 5555-0000'],
    representanteTecnico: null,
    latitud: -34.58 - ((i * 7) % 10) * 0.008,
    longitud: -58.38 - ((i * 11) % 13) * 0.01,
    importancia: ['ALTA', 'MEDIA', 'BAJA'][i % 3],
    ...extra,
  }
  return [id, t]
}

// Pendientes
for (let i = 0; i < 18; i++) {
  const [id, t] = trabajo(i, {
    estado: 'PENDIENTE',
    inspectorId: inspectores[i % 3],
    vencimiento: Timestamp.fromDate(h(-30 + i * 8)),
    ...(i === 4 ? { clienteAusenteFecha: Timestamp.fromDate(h(-2)) } : {}),
  })
  batch.set(db.doc(`trabajos/${id}`), t)
}
// Realizados: hoy y los últimos 35 días
for (let i = 0; i < 60; i++) {
  const dias = i < 8 ? 0 : Math.floor((i - 8) / 1.5) + 1
  const fecha = new Date(ahora)
  fecha.setDate(fecha.getDate() - dias)
  fecha.setHours(8 + (i % 9), (i * 13) % 60, 0, 0)
  if (fecha > ahora) fecha.setTime(ahora.getTime() - (i + 1) * 60_000)
  const inspector = inspectores[i % 3]
  const venc = new Date(fecha.getTime() + (i % 7 === 0 ? -5 : 20) * 3600_000)
  const estado = i % 5 === 0 ? 'EN_DIBUJO' : i % 11 === 0 ? 'DIBUJO_ENTREGADO' : 'COMPLETADO'
  const [id, t] = trabajo(100 + i, { estado, inspectorId: inspector, vencimiento: Timestamp.fromDate(venc), fechaCompletado: Timestamp.fromDate(fecha) })
  batch.set(db.doc(`trabajos/${id}`), t)
  const rechazado = i % 6 === 0
  batch.set(db.doc(`resultados/${id}`), {
    trabajoId: id,
    inspectorId: inspector,
    inspectorNombre: usuarios.find((u) => uids[u.email] === inspector).nombre,
    veredicto: rechazado ? 'RECHAZADO' : 'APROBADO',
    observaciones: rechazado ? 'Medidor sin precinto. Se requiere regularizar la instalación.' : 'Instalación en condiciones.',
    fecha: Timestamp.fromDate(fecha),
    fotos: {},
  })
}
await batch.commit()
console.log('Datos de prueba cargados. Ingresá con supervisor@demo.com / demo1234')
