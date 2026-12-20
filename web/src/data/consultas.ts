import {
  collection,
  documentId,
  getDocs,
  limit,
  onSnapshot,
  orderBy,
  query,
  Timestamp,
  where,
  type Query,
  type DocumentData,
} from 'firebase/firestore'
import { useEffect, useMemo, useState } from 'react'
import { COL, db } from '../lib/firebase'
import { aCertificacion, aResultado, aTrabajo, aUsuario } from '../lib/mapeos'
import type { Certificacion, Realizado, Resultado, Trabajo, Usuario } from '../lib/tipos'
import { mensajeError } from './sesion'

export interface Estado<T> {
  datos: T
  cargando: boolean
  error: string | null
}

/** Firestore acepta hasta 30 valores en un filtro "in". */
const TAM_LOTE_IN = 30

export function lotes<T>(xs: T[], tam = TAM_LOTE_IN): T[][] {
  const r: T[][] = []
  for (let i = 0; i < xs.length; i += tam) r.push(xs.slice(i, i + tam))
  return r
}

function useConsulta<T>(q: Query<DocumentData> | null, mapear: (d: import('firebase/firestore').QueryDocumentSnapshot) => T | null, deps: unknown[]): Estado<T[]> {
  const [estado, setEstado] = useState<Estado<T[]>>({ datos: [], cargando: true, error: null })
  useEffect(() => {
    if (!q) {
      setEstado({ datos: [], cargando: false, error: null })
      return
    }
    setEstado((e) => ({ ...e, cargando: true, error: null }))
    return onSnapshot(
      q,
      (snap) => {
        setEstado({ datos: snap.docs.map(mapear).filter((x): x is T => x != null), cargando: false, error: null })
      },
      (e) => setEstado({ datos: [], cargando: false, error: mensajeError(e) }),
    )
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps)
  return estado
}

// ---------- Usuarios ----------

export function useUsuarios(): Estado<Usuario[]> {
  return useConsulta(query(collection(db, COL.usuarios)), aUsuario, [])
}

// ---------- Trabajos pendientes de un inspector ----------

export function usePendientesDeInspector(inspectorId: string | null): Estado<Trabajo[]> {
  const q = inspectorId
    ? query(collection(db, COL.trabajos), where('inspectorId', '==', inspectorId), where('estado', '==', 'PENDIENTE'))
    : null
  return useConsulta(q, aTrabajo, [inspectorId])
}

/** Todos los pendientes (para contar cuántos tiene cada inspector). */
export function usePendientes(): Estado<Trabajo[]> {
  return useConsulta(query(collection(db, COL.trabajos), where('estado', '==', 'PENDIENTE')), aTrabajo, [])
}

// ---------- Realizados ----------

/**
 * Trabajos inspeccionados entre dos fechas (inclusive), en vivo. La fecha de realización es la del
 * resultado que registró el inspector (resultados/{id}.fecha), que existe en todos los trabajos,
 * también en los anteriores a fechaCompletado.
 */
export function useRealizados(inicio: Date, fin: Date): Estado<Realizado[]> {
  const ini = inicio.getTime()
  const f = fin.getTime()
  const resultados = useConsulta(
    query(
      collection(db, COL.resultados),
      where('fecha', '>=', Timestamp.fromMillis(ini)),
      where('fecha', '<=', Timestamp.fromMillis(f)),
      orderBy('fecha', 'desc'),
    ),
    aResultado,
    [ini, f],
  )
  const ids = useMemo(() => resultados.datos.map((r) => r.trabajoId), [resultados.datos])
  const trabajos = useTrabajosPorIds(ids)

  return useMemo(() => {
    const porId = new Map(trabajos.datos.map((t) => [t.id, t]))
    const datos = resultados.datos
      .map((resultado) => ({ resultado, trabajo: porId.get(resultado.trabajoId) }))
      .filter((x): x is Realizado => x.trabajo != null && x.trabajo.estado !== 'PENDIENTE')
    return {
      datos,
      cargando: resultados.cargando || trabajos.cargando,
      error: resultados.error ?? trabajos.error,
    }
  }, [resultados, trabajos])
}

/** Escucha en vivo los trabajos con esos ids (en lotes de 30). */
function useTrabajosPorIds(ids: string[]): Estado<Trabajo[]> {
  const clave = useMemo(() => [...new Set(ids)].sort().join('|'), [ids])
  const [estado, setEstado] = useState<Estado<Trabajo[]>>({ datos: [], cargando: true, error: null })
  useEffect(() => {
    const unicos = clave ? clave.split('|') : []
    if (unicos.length === 0) {
      setEstado({ datos: [], cargando: false, error: null })
      return
    }
    const grupos = lotes(unicos)
    const porLote: (Trabajo[] | undefined)[] = grupos.map(() => undefined)
    setEstado((e) => ({ ...e, cargando: true, error: null }))
    const bajas = grupos.map((grupo, i) =>
      onSnapshot(
        query(collection(db, COL.trabajos), where(documentId(), 'in', grupo)),
        (snap) => {
          porLote[i] = snap.docs.map(aTrabajo).filter((t): t is Trabajo => t != null)
          const listos = porLote.every((x) => x !== undefined)
          setEstado({ datos: porLote.flatMap((x) => x ?? []), cargando: !listos, error: null })
        },
        (e) => setEstado({ datos: [], cargando: false, error: mensajeError(e) }),
      ),
    )
    return () => bajas.forEach((b) => b())
  }, [clave])
  return estado
}

/** Lectura única (para volver a descargar el Excel de una certificación). */
export async function obtenerRealizadosPorIds(ids: string[]): Promise<Realizado[]> {
  const trabajos = new Map<string, Trabajo>()
  const resultados = new Map<string, Resultado>()
  await Promise.all(
    lotes(ids).map(async (grupo) => {
      const [ts, rs] = await Promise.all([
        getDocs(query(collection(db, COL.trabajos), where(documentId(), 'in', grupo))),
        getDocs(query(collection(db, COL.resultados), where(documentId(), 'in', grupo))),
      ])
      ts.docs.forEach((d) => {
        const t = aTrabajo(d)
        if (t) trabajos.set(t.id, t)
      })
      rs.docs.forEach((d) => {
        const r = aResultado(d)
        if (r) resultados.set(d.id, r)
      })
    }),
  )
  return ids.flatMap((id) => {
    const trabajo = trabajos.get(id)
    const resultado = resultados.get(id)
    return trabajo && resultado ? [{ trabajo, resultado }] : []
  })
}

// ---------- Certificaciones ----------

export function useCertificaciones(max = 200): Estado<Certificacion[]> {
  return useConsulta(query(collection(db, COL.certificaciones), orderBy('fecha', 'desc'), limit(max)), aCertificacion, [max])
}
