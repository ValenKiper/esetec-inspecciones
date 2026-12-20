// Contenido de la planilla de certificación, sin depender de ExcelJS (se puede testear).
import { enPlazo, fmtFecha, fmtHora } from './fechas'
import type { Realizado, TipoCertificacion, Usuario } from './tipos'
import { ESTADO_TEXTO } from './tipos'

export interface Columna {
  titulo: string
  ancho: number
  /** Texto largo: se ajusta en varias líneas. */
  ajustar?: boolean
  centrado?: boolean
}

export const COLUMNAS: Columna[] = [
  { titulo: 'N°', ancho: 6, centrado: true },
  { titulo: 'Fecha inspección', ancho: 14, centrado: true },
  { titulo: 'Hora', ancho: 8, centrado: true },
  { titulo: 'PIT', ancho: 14 },
  { titulo: 'PIT origen', ancho: 14 },
  { titulo: 'Servicio', ancho: 16 },
  { titulo: 'Tipo de pedido', ancho: 22, ajustar: true },
  { titulo: 'Dirección', ancho: 32, ajustar: true },
  { titulo: 'Entre calles', ancho: 24, ajustar: true },
  { titulo: 'Partido', ancho: 16 },
  { titulo: 'Cliente', ancho: 24, ajustar: true },
  { titulo: 'N° cliente', ancho: 13 },
  { titulo: 'Inspector', ancho: 22 },
  { titulo: 'Veredicto', ancho: 12, centrado: true },
  { titulo: 'Observaciones', ancho: 44, ajustar: true },
  { titulo: 'Vencimiento', ancho: 13, centrado: true },
  { titulo: 'En plazo', ancho: 10, centrado: true },
  { titulo: 'Estado', ancho: 17 },
  { titulo: 'Fotos', ancho: 8, centrado: true },
]

export type Fila = (string | number)[]

export function nombreInspector(r: Realizado, usuarios: Map<string, Usuario>): string {
  return usuarios.get(r.resultado.inspectorId)?.nombre ?? r.resultado.inspectorNombre ?? 'Sin nombre'
}

/** Orden de la planilla: por fecha y hora de inspección, y a igual hora por inspector y PIT. */
export function ordenar(realizados: Realizado[], usuarios: Map<string, Usuario>): Realizado[] {
  return [...realizados].sort(
    (a, b) =>
      a.resultado.fecha.getTime() - b.resultado.fecha.getTime() ||
      nombreInspector(a, usuarios).localeCompare(nombreInspector(b, usuarios), 'es') ||
      a.trabajo.nroPit.localeCompare(b.trabajo.nroPit, 'es', { numeric: true }),
  )
}

export function filas(realizados: Realizado[], usuarios: Map<string, Usuario>): Fila[] {
  return ordenar(realizados, usuarios).map(({ trabajo: t, resultado: r }, i) => [
    i + 1,
    fmtFecha(r.fecha),
    fmtHora(r.fecha),
    t.nroPit,
    t.pitOrigen ?? '',
    t.servicio,
    t.tipoPedido,
    t.direccion,
    t.entreCalles ?? '',
    t.partido ?? '',
    t.cliente ?? '',
    t.nroCliente ?? '',
    nombreInspector({ trabajo: t, resultado: r }, usuarios),
    r.veredicto === 'APROBADO' ? 'Aprobado' : 'Rechazado',
    r.observaciones,
    fmtFecha(t.vencimiento),
    enPlazo(t.vencimiento, r.fecha) ? 'Sí' : 'No',
    ESTADO_TEXTO[t.estado],
    r.fotos.length,
  ])
}

export interface ResumenInspector {
  inspector: string
  total: number
  aprobados: number
  rechazados: number
  fueraDePlazo: number
}

export function resumenPorInspector(realizados: Realizado[], usuarios: Map<string, Usuario>): ResumenInspector[] {
  const m = new Map<string, ResumenInspector>()
  for (const r of realizados) {
    const nombre = nombreInspector(r, usuarios)
    const x = m.get(nombre) ?? { inspector: nombre, total: 0, aprobados: 0, rechazados: 0, fueraDePlazo: 0 }
    x.total++
    if (r.resultado.veredicto === 'APROBADO') x.aprobados++
    else x.rechazados++
    if (!enPlazo(r.trabajo.vencimiento, r.resultado.fecha)) x.fueraDePlazo++
    m.set(nombre, x)
  }
  return [...m.values()].sort((a, b) => a.inspector.localeCompare(b.inspector, 'es'))
}

export function titulo(tipo: TipoCertificacion | null): string {
  if (tipo === 'DIARIA') return 'Certificación diaria de trabajos'
  if (tipo === 'MENSUAL') return 'Certificación de cierre de período'
  return 'Trabajos realizados'
}

function ymd(d: Date): string {
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
}

export function nombreArchivo(tipo: TipoCertificacion | null, desde: Date, hasta: Date): string {
  const base = tipo === 'DIARIA' ? 'Certificacion_diaria' : tipo === 'MENSUAL' ? 'Certificacion_cierre' : 'Trabajos_realizados'
  const mismoDia = ymd(desde) === ymd(hasta)
  return `InspecTrack_${base}_${mismoDia ? ymd(desde) : `${ymd(desde)}_al_${ymd(hasta)}`}.xlsx`
}
