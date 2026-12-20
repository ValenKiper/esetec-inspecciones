import { enPlazo, urgencia } from './fechas'
import type { Importancia, Realizado, Trabajo, Urgencia, Usuario, Veredicto } from './tipos'
import { nombreInspector } from './planilla'

/** Normaliza para buscar sin importar mayúsculas ni acentos. */
export function normalizar(s: string): string {
  return s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim()
}

export type FiltroCert = 'todos' | 'sinDiaria' | 'conDiaria' | 'sinCierre' | 'conCierre'

export interface FiltrosRealizados {
  texto: string
  inspectorId: string // '' = todos
  veredicto: Veredicto | ''
  plazo: '' | 'en' | 'fuera'
  cert: FiltroCert
}

export const FILTROS_VACIOS: FiltrosRealizados = { texto: '', inspectorId: '', veredicto: '', plazo: '', cert: 'todos' }

export function filtrarRealizados(lista: Realizado[], f: FiltrosRealizados, usuarios: Map<string, Usuario>): Realizado[] {
  const q = normalizar(f.texto)
  return lista.filter((r) => {
    const t = r.trabajo
    if (f.inspectorId && r.resultado.inspectorId !== f.inspectorId) return false
    if (f.veredicto && r.resultado.veredicto !== f.veredicto) return false
    if (f.plazo) {
      const ok = enPlazo(t.vencimiento, r.resultado.fecha)
      if ((f.plazo === 'en') !== ok) return false
    }
    switch (f.cert) {
      case 'sinDiaria':
        if (t.certificacionDiariaId) return false
        break
      case 'conDiaria':
        if (!t.certificacionDiariaId) return false
        break
      case 'sinCierre':
        if (t.certificacionMensualId) return false
        break
      case 'conCierre':
        if (!t.certificacionMensualId) return false
        break
    }
    if (q) {
      const hay = normalizar(
        [t.nroPit, t.pitOrigen, t.direccion, t.partido, t.cliente, t.nroCliente, t.tipoPedido, t.servicio, nombreInspector(r, usuarios)]
          .filter(Boolean)
          .join(' '),
      )
      if (!q.split(/\s+/).every((p) => hay.includes(p))) return false
    }
    return true
  })
}

export interface FiltrosPendientes {
  texto: string
  importancia: Importancia | ''
  urgencia: Urgencia | ''
  soloAusentes: boolean
}

export const FILTROS_PENDIENTES_VACIOS: FiltrosPendientes = { texto: '', importancia: '', urgencia: '', soloAusentes: false }

export function filtrarPendientes(lista: Trabajo[], f: FiltrosPendientes, ahora = new Date()): Trabajo[] {
  const q = normalizar(f.texto)
  return lista.filter((t) => {
    if (f.importancia && t.importancia !== f.importancia) return false
    if (f.urgencia && urgencia(t, ahora) !== f.urgencia) return false
    if (f.soloAusentes && !t.clienteAusenteFecha) return false
    if (q) {
      const hay = normalizar([t.nroPit, t.direccion, t.partido, t.cliente, t.tipoPedido].filter(Boolean).join(' '))
      if (!q.split(/\s+/).every((p) => hay.includes(p))) return false
    }
    return true
  })
}

const PESO_IMPORTANCIA: Record<Importancia, number> = { ALTA: 0, MEDIA: 1, BAJA: 2 }

/** Orden por defecto de los pendientes: primero la ruta (si hay), después vencimiento e importancia. */
export function ordenarPendientes(lista: Trabajo[]): Trabajo[] {
  return [...lista].sort((a, b) => {
    const ra = a.ordenRuta ?? Infinity
    const rb = b.ordenRuta ?? Infinity
    if (ra !== rb) return ra - rb
    return a.vencimiento.getTime() - b.vencimiento.getTime() || PESO_IMPORTANCIA[a.importancia] - PESO_IMPORTANCIA[b.importancia]
  })
}
