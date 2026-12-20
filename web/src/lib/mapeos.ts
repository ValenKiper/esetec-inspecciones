import type { DocumentData, DocumentSnapshot, QueryDocumentSnapshot } from 'firebase/firestore'
import { Timestamp } from 'firebase/firestore'
import type {
  Certificacion,
  EstadoTrabajo,
  Foto,
  Importancia,
  QuienRuta,
  Resultado,
  Rol,
  TipoCertificacion,
  Trabajo,
  Usuario,
  Veredicto,
  Zona,
} from './tipos'

type Doc = DocumentSnapshot<DocumentData> | QueryDocumentSnapshot<DocumentData>

const ESTADOS: EstadoTrabajo[] = ['PENDIENTE', 'COMPLETADO', 'EN_DIBUJO', 'DIBUJO_ENTREGADO']
const ROLES: Rol[] = ['INSPECTOR', 'SUPERVISOR', 'DIBUJANTE']
const ZONAS: Zona[] = ['CAPITAL', 'PROVINCIA']
const VEREDICTOS: Veredicto[] = ['APROBADO', 'RECHAZADO']
const IMPORTANCIAS: Importancia[] = ['ALTA', 'MEDIA', 'BAJA']
const QUIENES: QuienRuta[] = ['SUPERVISOR', 'INSPECTOR']
const TIPOS_CERT: TipoCertificacion[] = ['DIARIA', 'MENSUAL']

function texto(v: unknown): string | null {
  return typeof v === 'string' ? v : null
}

function numero(v: unknown): number | null {
  return typeof v === 'number' && Number.isFinite(v) ? v : null
}

function fecha(v: unknown): Date | null {
  return v instanceof Timestamp ? v.toDate() : null
}

function enumeracion<T extends string>(v: unknown, valores: readonly T[]): T | null {
  return typeof v === 'string' && (valores as readonly string[]).includes(v) ? (v as T) : null
}

function avisarInvalido(d: Doc, campo: string): null {
  console.warn(`Documento ${d.ref.path} sin el campo obligatorio '${campo}'; se ignora`)
  return null
}

/** Igual que DocumentSnapshot.aTrabajo() de la app: null si faltan campos obligatorios. */
export function aTrabajo(d: Doc): Trabajo | null {
  const x = d.data()
  if (!x) return null
  const nroPit = texto(x.nroPit)
  if (!nroPit) return avisarInvalido(d, 'nroPit')
  const direccion = texto(x.direccion)
  if (direccion == null) return avisarInvalido(d, 'direccion')
  const vencimiento = fecha(x.vencimiento)
  if (!vencimiento) return avisarInvalido(d, 'vencimiento')
  const estado = enumeracion(x.estado, ESTADOS)
  if (!estado) return avisarInvalido(d, 'estado')
  return {
    id: d.id,
    nroPit,
    pitOrigen: texto(x.pitOrigen),
    servicio: texto(x.servicio) ?? '',
    tipoPedido: texto(x.tipoPedido) ?? '',
    direccion,
    entreCalles: texto(x.entreCalles),
    partido: texto(x.partido),
    cliente: texto(x.cliente),
    nroCliente: texto(x.nroCliente),
    telefonos: Array.isArray(x.telefonos) ? x.telefonos.filter((t): t is string => typeof t === 'string') : [],
    representanteTecnico: texto(x.representanteTecnico),
    vencimiento,
    estado,
    inspectorId: texto(x.inspectorId),
    latitud: numero(x.latitud),
    longitud: numero(x.longitud),
    importancia: enumeracion(x.importancia, IMPORTANCIAS) ?? 'MEDIA',
    dibujanteNombre: texto(x.dibujanteNombre),
    cadUrl: texto(x.cadUrl),
    ordenRuta: numero(x.ordenRuta),
    rutaDefinidaPor: enumeracion(x.rutaDefinidaPor, QUIENES),
    rutaActualizada: fecha(x.rutaActualizada),
    fechaCompletado: fecha(x.fechaCompletado),
    clienteAusenteFecha: fecha(x.clienteAusenteFecha),
    certificacionDiariaId: texto(x.certificacionDiariaId),
    fechaCertificacionDiaria: fecha(x.fechaCertificacionDiaria),
    certificacionMensualId: texto(x.certificacionMensualId),
    fechaCertificacionMensual: fecha(x.fechaCertificacionMensual),
  }
}

/** Fotos: mapa { nombre: url } (url null mientras no se subió) o, formato viejo, lista de URLs. */
function leerFotos(campo: unknown): Foto[] {
  if (Array.isArray(campo)) {
    return campo
      .filter((u): u is string => typeof u === 'string')
      .map((url, i) => ({ nombre: `foto_${i}`, url }))
  }
  if (campo && typeof campo === 'object') {
    return Object.entries(campo as Record<string, unknown>)
      .map(([nombre, url]) => ({ nombre, url: texto(url) }))
      .sort((a, b) => a.nombre.localeCompare(b.nombre))
  }
  return []
}

export function aResultado(d: Doc): Resultado | null {
  const x = d.data()
  if (!x) return null
  const inspectorId = texto(x.inspectorId)
  if (!inspectorId) return avisarInvalido(d, 'inspectorId')
  const veredicto = enumeracion(x.veredicto, VEREDICTOS)
  if (!veredicto) return avisarInvalido(d, 'veredicto')
  const f = fecha(x.fecha)
  if (!f) return avisarInvalido(d, 'fecha')
  return {
    trabajoId: texto(x.trabajoId) ?? d.id,
    inspectorId,
    inspectorNombre: texto(x.inspectorNombre),
    veredicto,
    observaciones: texto(x.observaciones) ?? '',
    fecha: f,
    fotos: leerFotos(x.fotos),
  }
}

export function aUsuario(d: Doc): Usuario | null {
  const x = d.data()
  if (!x) return null
  const nombre = texto(x.nombre)
  const rol = enumeracion(x.rol, ROLES)
  const zona = enumeracion(x.zona, ZONAS)
  if (!nombre || !rol || !zona) return avisarInvalido(d, 'nombre/rol/zona')
  return { id: d.id, nombre, rol, zona, email: texto(x.email) ?? undefined }
}

export function aCertificacion(d: Doc): Certificacion | null {
  const x = d.data()
  if (!x) return null
  const tipo = enumeracion(x.tipo, TIPOS_CERT)
  const desde = fecha(x.desde)
  const hasta = fecha(x.hasta)
  const f = fecha(x.fecha)
  if (!tipo || !desde || !hasta || !f) return avisarInvalido(d, 'tipo/desde/hasta/fecha')
  const trabajoIds = Array.isArray(x.trabajoIds) ? x.trabajoIds.filter((t): t is string => typeof t === 'string') : []
  return {
    id: d.id,
    tipo,
    desde,
    hasta,
    trabajoIds,
    cantidad: numero(x.cantidad) ?? trabajoIds.length,
    aprobados: numero(x.aprobados) ?? 0,
    rechazados: numero(x.rechazados) ?? 0,
    creadaPorId: texto(x.creadaPorId) ?? '',
    creadaPorNombre: texto(x.creadaPorNombre) ?? '',
    fecha: f,
    anulada: x.anulada === true,
    anuladaPorNombre: texto(x.anuladaPorNombre),
    fechaAnulacion: fecha(x.fechaAnulacion),
  }
}
