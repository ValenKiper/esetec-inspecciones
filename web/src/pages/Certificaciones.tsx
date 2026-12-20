import { useState } from 'react'
import { useAvisos } from '../components/avisos'
import { Boton, Cargando, Encabezado, ErrorCaja, Insignia, Modal, Segmentado, Tarjeta, Vacio } from '../components/ui'
import { anularCertificacion } from '../data/acciones'
import { obtenerRealizadosPorIds, useCertificaciones } from '../data/consultas'
import { mensajeError, useSupervisor } from '../data/sesion'
import { useListaUsuarios } from '../data/usuarios'
import { descargarPlanilla } from '../lib/excel'
import { fmtFecha, fmtFechaHora } from '../lib/fechas'
import type { Certificacion } from '../lib/tipos'

export function Certificaciones() {
  const yo = useSupervisor()
  const avisar = useAvisos()
  const { porId } = useListaUsuarios()
  const { datos, cargando, error } = useCertificaciones()
  const [filtro, setFiltro] = useState<'todas' | 'DIARIA' | 'MENSUAL'>('todas')
  const [descargando, setDescargando] = useState<string | null>(null)
  const [anular, setAnular] = useState<Certificacion | null>(null)
  const [anulando, setAnulando] = useState(false)

  const lista = datos.filter((c) => filtro === 'todas' || c.tipo === filtro)

  async function descargar(c: Certificacion) {
    setDescargando(c.id)
    try {
      const realizados = await obtenerRealizadosPorIds(c.trabajoIds)
      if (realizados.length < c.trabajoIds.length) {
        avisar(`${c.trabajoIds.length - realizados.length} trabajos de esta certificación ya no existen y no aparecen en el Excel.`, 'error')
      }
      await descargarPlanilla({
        tipo: c.tipo,
        desde: c.desde,
        hasta: c.hasta,
        realizados,
        usuarios: porId,
        generadoPor: c.creadaPorNombre,
        certificacionId: c.id,
        fechaCertificacion: c.fecha,
      })
    } catch (e) {
      avisar(mensajeError(e), 'error')
    } finally {
      setDescargando(null)
    }
  }

  async function confirmarAnular() {
    if (!anular) return
    setAnulando(true)
    try {
      await anularCertificacion({ id: anular.id, tipo: anular.tipo, trabajoIds: anular.trabajoIds, supervisor: yo })
      avisar('Certificación anulada. Sus trabajos se pueden volver a certificar.')
      setAnular(null)
    } catch (e) {
      avisar(mensajeError(e), 'error')
    } finally {
      setAnulando(false)
    }
  }

  return (
    <>
      <Encabezado
        titulo="Certificaciones"
        detalle="Historial de certificaciones diarias y de cierre. Podés volver a descargar el Excel de cualquiera."
        acciones={
          <Segmentado
            valor={filtro}
            alCambiar={setFiltro}
            opciones={[
              { valor: 'todas', texto: 'Todas' },
              { valor: 'DIARIA', texto: 'Diarias' },
              { valor: 'MENSUAL', texto: 'Cierres' },
            ]}
          />
        }
      />
      <Tarjeta>
        {error ? (
          <div className="p-4">
            <ErrorCaja mensaje={error} />
          </div>
        ) : cargando && datos.length === 0 ? (
          <Cargando />
        ) : lista.length === 0 ? (
          <Vacio titulo="Todavía no hay certificaciones" detalle="Se crean desde la pantalla Certificar." />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                <tr className="border-b border-slate-200">
                  <th className="px-4 py-2.5 font-semibold">Tipo</th>
                  <th className="px-4 py-2.5 font-semibold">Período</th>
                  <th className="px-4 py-2.5 font-semibold">Trabajos</th>
                  <th className="px-4 py-2.5 font-semibold">Certificada por</th>
                  <th className="px-4 py-2.5 font-semibold">Fecha</th>
                  <th className="px-4 py-2.5" />
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {lista.map((c) => (
                  <tr key={c.id} className={c.anulada ? 'text-slate-400' : ''}>
                    <td className="px-4 py-3">
                      <div className="flex flex-wrap gap-1">
                        {c.tipo === 'DIARIA' ? <Insignia tono="azul">Diaria</Insignia> : <Insignia tono="violeta">Cierre</Insignia>}
                        {c.anulada && (
                          <Insignia tono="rojo" title={`Anulada por ${c.anuladaPorNombre ?? '—'} el ${fmtFechaHora(c.fechaAnulacion)}`}>
                            Anulada
                          </Insignia>
                        )}
                      </div>
                    </td>
                    <td className="whitespace-nowrap px-4 py-3 tabular-nums">
                      {c.desde.toDateString() === c.hasta.toDateString() ? fmtFecha(c.desde) : `${fmtFecha(c.desde)} al ${fmtFecha(c.hasta)}`}
                    </td>
                    <td className="px-4 py-3 tabular-nums">
                      <b>{c.cantidad}</b> <span className="text-xs text-slate-500">({c.aprobados} aprob. · {c.rechazados} rech.)</span>
                    </td>
                    <td className="px-4 py-3">{c.creadaPorNombre}</td>
                    <td className="whitespace-nowrap px-4 py-3 tabular-nums">{fmtFechaHora(c.fecha)}</td>
                    <td className="px-4 py-3">
                      <div className="flex justify-end gap-2">
                        <Boton variante="secundario" className="h-8 text-xs" cargando={descargando === c.id} onClick={() => void descargar(c)}>
                          Descargar Excel
                        </Boton>
                        {!c.anulada && (
                          <Boton variante="fantasma" className="h-8 text-xs text-vencido hover:bg-red-50" onClick={() => setAnular(c)}>
                            Anular
                          </Boton>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Tarjeta>

      {anular && (
        <Modal
          titulo="¿Anular esta certificación?"
          alCerrar={() => !anulando && setAnular(null)}
          acciones={
            <>
              <Boton variante="fantasma" disabled={anulando} onClick={() => setAnular(null)}>
                Cancelar
              </Boton>
              <Boton variante="peligro" cargando={anulando} onClick={() => void confirmarAnular()}>
                Anular certificación
              </Boton>
            </>
          }
        >
          Los {anular.cantidad} trabajos de la certificación {anular.tipo === 'DIARIA' ? 'diaria' : 'de cierre'} del{' '}
          {fmtFecha(anular.desde)}
          {anular.desde.toDateString() !== anular.hasta.toDateString() && <> al {fmtFecha(anular.hasta)}</>} vuelven a quedar sin certificar. La certificación
          queda en el historial marcada como anulada, a tu nombre.
        </Modal>
      )}
    </>
  )
}
