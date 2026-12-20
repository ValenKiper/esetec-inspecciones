import { collection, deleteField, doc, getDocs, query, serverTimestamp, Timestamp, where, documentId, writeBatch, type WriteBatch } from 'firebase/firestore'
import { COL, db } from '../lib/firebase'
import type { Importancia, Realizado, TipoCertificacion, Usuario } from '../lib/tipos'
import { lotes } from './consultas'

/** Un batch de Firestore admite 500 escrituras; dejamos margen. */
const TAM_BATCH = 450

/**
 * Escribe en lotes. "alFinal" va en el último lote: con 450 trabajos o menos todo es atómico, y si
 * hay más y se corta a mitad, el documento principal (certificación) no queda escrito.
 */
async function enBatches<T>(items: T[], escribir: (b: WriteBatch, item: T) => void, alFinal?: (b: WriteBatch) => void) {
  const grupos = items.length ? lotes(items, TAM_BATCH) : [[]]
  for (let i = 0; i < grupos.length; i++) {
    const b = writeBatch(db)
    if (i === grupos.length - 1 && alFinal) alFinal(b)
    grupos[i].forEach((it) => escribir(b, it))
    await b.commit()
  }
}

// ---------- Ruta ----------

/**
 * Guarda la ruta que arma el supervisor: ordenRuta 1..n en el orden dado. Para el inspector es
 * obligatoria hasta que el supervisor la cambie o la quite. Los trabajos que quedan fuera de la
 * ruta pierden el orden. Al entrar en una ruta nueva se limpia "cliente ausente" (vuelve a ser una
 * parada a visitar).
 */
export async function guardarRuta(ordenados: string[], fueraDeRuta: string[]): Promise<void> {
  const items = [
    ...ordenados.map((id, i) => ({ id, orden: i + 1 as number | null })),
    ...fueraDeRuta.map((id) => ({ id, orden: null })),
  ]
  await enBatches(items, (b, { id, orden }) => {
    b.update(
      doc(db, COL.trabajos, id),
      orden == null
        ? { ordenRuta: null, rutaDefinidaPor: null, rutaActualizada: serverTimestamp() }
        : { ordenRuta: orden, rutaDefinidaPor: 'SUPERVISOR', rutaActualizada: serverTimestamp(), clienteAusenteFecha: null },
    )
  })
}

/** Quita la ruta: el inspector vuelve a poder armar la suya. */
export async function quitarRuta(ids: string[]): Promise<void> {
  await enBatches(ids, (b, id) => {
    b.update(doc(db, COL.trabajos, id), { ordenRuta: null, rutaDefinidaPor: null, rutaActualizada: serverTimestamp() })
  })
}

export async function cambiarImportancia(trabajoId: string, importancia: Importancia): Promise<void> {
  const b = writeBatch(db)
  b.update(doc(db, COL.trabajos, trabajoId), { importancia })
  await b.commit()
}

// ---------- Certificación ----------

const CAMPOS = {
  DIARIA: { id: 'certificacionDiariaId', fecha: 'fechaCertificacionDiaria' },
  MENSUAL: { id: 'certificacionMensualId', fecha: 'fechaCertificacionMensual' },
} as const

/** Id nuevo para una certificación; se genera antes de escribir para poder reintentar sin duplicar. */
export function nuevoIdCertificacion(): string {
  return doc(collection(db, COL.certificaciones)).id
}

/**
 * Certifica los trabajos: crea certificaciones/{id} y marca cada trabajo con el id y la fecha.
 * Las escrituras son idempotentes (mismo id), así que si se corta a mitad se puede reintentar.
 */
export async function certificar(params: {
  id: string
  tipo: TipoCertificacion
  desde: Date
  hasta: Date
  realizados: Realizado[]
  supervisor: Usuario
}): Promise<Date> {
  const { id, tipo, desde, hasta, realizados, supervisor } = params
  const ahora = new Date()
  const campos = CAMPOS[tipo]
  const aprobados = realizados.filter((r) => r.resultado.veredicto === 'APROBADO').length
  await enBatches(
    realizados,
    (b, r) => {
      b.update(doc(db, COL.trabajos, r.trabajo.id), { [campos.id]: id, [campos.fecha]: Timestamp.fromDate(ahora) })
    },
    (b) => {
      b.set(doc(db, COL.certificaciones, id), {
        tipo,
        desde: Timestamp.fromDate(desde),
        hasta: Timestamp.fromDate(hasta),
        trabajoIds: realizados.map((r) => r.trabajo.id),
        cantidad: realizados.length,
        aprobados,
        rechazados: realizados.length - aprobados,
        creadaPorId: supervisor.id,
        creadaPorNombre: supervisor.nombre,
        fecha: Timestamp.fromDate(ahora),
        anulada: false,
      })
    },
  )
  return ahora
}

/**
 * Anula una certificación (por ejemplo, se certificó por error): los trabajos vuelven a quedar sin
 * certificar. Solo se limpian los que siguen apuntando a esta certificación.
 */
export async function anularCertificacion(params: { id: string; tipo: TipoCertificacion; trabajoIds: string[]; supervisor: Usuario }) {
  const { id, tipo, trabajoIds, supervisor } = params
  const campos = CAMPOS[tipo]
  const aLimpiar: string[] = []
  for (const grupo of lotes(trabajoIds)) {
    const snap = await getDocs(query(collection(db, COL.trabajos), where(documentId(), 'in', grupo)))
    snap.docs.forEach((d) => d.get(campos.id) === id && aLimpiar.push(d.id))
  }
  await enBatches(
    aLimpiar,
    (b, tid) => b.update(doc(db, COL.trabajos, tid), { [campos.id]: deleteField(), [campos.fecha]: deleteField() }),
    (b) =>
      b.update(doc(db, COL.certificaciones, id), {
        anulada: true,
        anuladaPorId: supervisor.id,
        anuladaPorNombre: supervisor.nombre,
        fechaAnulacion: serverTimestamp(),
      }),
  )
}
