import { useMemo, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useAvisos } from '../components/avisos'
import { DetalleTrabajo } from '../components/DetalleTrabajo'
import { InsigniaAusente, InsigniaImportancia, InsigniaUrgencia } from '../components/insignias'
import { ListaRuta } from '../components/ListaRuta'
import { Mapa, type PuntoMapa } from '../components/Mapa'
import { Boton, Cargando, Encabezado, ErrorCaja, Insignia, Kpi, Modal, Tarjeta, Vacio } from '../components/ui'
import { cambiarImportancia, guardarRuta, quitarRuta } from '../data/acciones'
import { usePendientesDeInspector } from '../data/consultas'
import { mensajeError } from '../data/sesion'
import { useListaUsuarios } from '../data/usuarios'
import { fmtFecha, fmtFechaHora, urgencia } from '../lib/fechas'
import { FILTROS_PENDIENTES_VACIOS, filtrarPendientes, ordenarPendientes, type FiltrosPendientes } from '../lib/filtros'
import { distanciaTotalKm, sugerirOrdenPorCercania } from '../lib/ruta'
import type { Importancia, Trabajo } from '../lib/tipos'
import { ZONA_TEXTO } from '../lib/tipos'

function Filtros({ f, alCambiar }: { f: FiltrosPendientes; alCambiar: (f: FiltrosPendientes) => void }) {
  return (
    <div className="flex flex-wrap items-center gap-2">
      <input type="search" className="campo w-56" placeholder="Buscar PIT, dirección…" value={f.texto} onChange={(e) => alCambiar({ ...f, texto: e.target.value })} />
      <select aria-label="Importancia" className="campo" value={f.importancia} onChange={(e) => alCambiar({ ...f, importancia: e.target.value as FiltrosPendientes['importancia'] })}>
        <option value="">Toda importancia</option>
        <option value="ALTA">Importancia alta</option>
        <option value="MEDIA">Importancia media</option>
        <option value="BAJA">Importancia baja</option>
      </select>
      <select aria-label="Vencimiento" className="campo" value={f.urgencia} onChange={(e) => alCambiar({ ...f, urgencia: e.target.value as FiltrosPendientes['urgencia'] })}>
        <option value="">Todo vencimiento</option>
        <option value="VENCIDO">Vencidos</option>
        <option value="VENCE_PRONTO">Vencen en 48 h</option>
        <option value="EN_PLAZO">En plazo</option>
      </select>
      <label className="flex items-center gap-1.5 text-sm text-slate-700">
        <input type="checkbox" className="h-4 w-4 accent-marca" checked={f.soloAusentes} onChange={(e) => alCambiar({ ...f, soloAusentes: e.target.checked })} />
        Solo cliente ausente
      </label>
    </div>
  )
}

export function Inspector() {
  const { id = '' } = useParams()
  const avisar = useAvisos()
  const { porId, cargando: cargandoU } = useListaUsuarios()
  const inspector = porId.get(id)
  const { datos, cargando, error } = usePendientesDeInspector(id)
  const [filtros, setFiltros] = useState(FILTROS_PENDIENTES_VACIOS)
  const [seleccionado, setSeleccionado] = useState<string | null>(null)
  const [abierto, setAbierto] = useState<Trabajo | null>(null)
  // Edición de ruta: ids en orden, o null si no se está editando.
  const [ruta, setRuta] = useState<string[] | null>(null)
  const [guardando, setGuardando] = useState(false)
  const [confirmarQuitar, setConfirmarQuitar] = useState(false)

  const ordenados = useMemo(() => ordenarPendientes(datos), [datos])
  const porIdTrabajo = useMemo(() => new Map(datos.map((t) => [t.id, t])), [datos])
  const visibles = useMemo(() => filtrarPendientes(ordenados, filtros), [ordenados, filtros])
  const rutaActual = ordenados.filter((t) => t.ordenRuta != null)
  const rutaDelSupervisor = rutaActual.some((t) => t.rutaDefinidaPor === 'SUPERVISOR')
  const rutaDelInspector = rutaActual.length > 0 && !rutaDelSupervisor
  const ahora = new Date()

  // En edición: los trabajos de la ruta (descartando los que ya no están pendientes) y el resto.
  const enRuta = ruta ? ruta.map((x) => porIdTrabajo.get(x)).filter((t): t is Trabajo => t != null) : []
  const idsEnRuta = new Set(enRuta.map((t) => t.id))
  const fuera = ruta ? visibles.filter((t) => !idsEnRuta.has(t.id)) : []

  const puntos: PuntoMapa[] = ruta
    ? [...enRuta.map((t, i) => ({ trabajo: t, numero: i + 1 })), ...fuera.map((t) => ({ trabajo: t, numero: null }))]
    : visibles.map((t) => ({ trabajo: t, numero: t.ordenRuta }))

  function empezarRuta() {
    setRuta(rutaActual.map((t) => t.id))
    setSeleccionado(null)
  }

  function tocarEnMapa(t: Trabajo) {
    if (!ruta) {
      setSeleccionado(t.id)
      setAbierto(t)
      return
    }
    // En edición, tocar un punto lo agrega al final de la ruta (o lo quita si ya estaba).
    setRuta(idsEnRuta.has(t.id) ? ruta.filter((x) => x !== t.id) : [...enRuta.map((x) => x.id), t.id])
    setSeleccionado(t.id)
  }

  async function guardar() {
    if (!ruta) return
    setGuardando(true)
    try {
      const ids = enRuta.map((t) => t.id)
      const resto = datos.filter((t) => !idsEnRuta.has(t.id) && t.ordenRuta != null).map((t) => t.id)
      await guardarRuta(ids, resto)
      avisar(ids.length ? `Ruta guardada: ${ids.length} paradas. ${inspector?.nombre ?? 'El inspector'} la ve en el celular.` : 'Ruta quitada.')
      setRuta(null)
    } catch (e) {
      avisar(mensajeError(e), 'error')
    } finally {
      setGuardando(false)
    }
  }

  async function quitar() {
    setGuardando(true)
    try {
      await quitarRuta(rutaActual.map((t) => t.id))
      avisar('Ruta quitada. El inspector puede armar la suya.')
      setConfirmarQuitar(false)
    } catch (e) {
      avisar(mensajeError(e), 'error')
    } finally {
      setGuardando(false)
    }
  }

  async function importancia(t: Trabajo, i: Importancia) {
    try {
      await cambiarImportancia(t.id, i)
    } catch (e) {
      avisar(mensajeError(e), 'error')
    }
  }

  if (!inspector && !cargandoU) {
    return <Vacio titulo="No se encontró el inspector" detalle="Volvé a la lista de inspectores." />
  }

  return (
    <>
      <Link to="/inspectores" className="mb-2 inline-block text-sm text-marca hover:underline">
        ← Inspectores
      </Link>
      <Encabezado
        titulo={inspector?.nombre ?? '…'}
        detalle={
          <>
            {inspector && ZONA_TEXTO[inspector.zona]} · {datos.length} trabajos pendientes
            {rutaDelSupervisor && <> · Ruta armada por el supervisor (el inspector la tiene que seguir)</>}
            {rutaDelInspector && <> · Ruta armada por el inspector</>}
          </>
        }
        acciones={
          ruta ? (
            <>
              <Boton variante="fantasma" onClick={() => setRuta(null)} disabled={guardando}>
                Cancelar
              </Boton>
              <Boton onClick={() => void guardar()} cargando={guardando}>
                {enRuta.length ? `Guardar ruta (${enRuta.length})` : 'Guardar sin ruta'}
              </Boton>
            </>
          ) : (
            <>
              {rutaDelSupervisor && (
                <Boton variante="secundario" onClick={() => setConfirmarQuitar(true)}>
                  Quitar ruta
                </Boton>
              )}
              <Boton onClick={empezarRuta} disabled={datos.length === 0}>
                {rutaDelSupervisor ? 'Cambiar ruta' : 'Armar ruta'}
              </Boton>
            </>
          )
        }
      />

      {!ruta && (
        <div className="mb-4 grid grid-cols-2 gap-3 md:grid-cols-4">
          <Kpi titulo="Pendientes" valor={datos.length} />
          <Kpi titulo="Vencidos" valor={datos.filter((t) => urgencia(t, ahora) === 'VENCIDO').length} tono="rojo" />
          <Kpi titulo="Vencen en 48 h" valor={datos.filter((t) => urgencia(t, ahora) === 'VENCE_PRONTO').length} tono="ambar" />
          <Kpi titulo="Cliente ausente" valor={datos.filter((t) => t.clienteAusenteFecha).length} tono="ambar" />
        </div>
      )}

      {ruta && (
        <div className="mb-4 rounded-lg border border-marca/30 bg-marca-claro/50 px-4 py-3 text-sm text-marca-texto">
          Tocá los puntos del mapa o el botón <b>+</b> en el orden en que querés que los visite. Arrastrá para reordenar.
          {rutaDelInspector && <> Esta ruta reemplaza la que había armado el inspector.</>} Mientras la ruta sea tuya, el inspector la tiene que seguir en ese orden.
        </div>
      )}

      {error && (
        <div className="mb-4">
          <ErrorCaja mensaje={error} />
        </div>
      )}

      <div className="grid gap-4 xl:grid-cols-[minmax(0,1fr)_minmax(0,1.1fr)]">
        <div className="flex min-w-0 flex-col gap-4">
          {ruta && (
            <Tarjeta className="p-3">
              <div className="mb-2 flex items-center justify-between">
                <h2 className="font-semibold">
                  Ruta{' '}
                  <span className="font-normal text-slate-500">
                    · {enRuta.length} {enRuta.length === 1 ? 'parada' : 'paradas'}
                    {enRuta.length > 1 && distanciaTotalKm(enRuta) > 0 && <> · ~{distanciaTotalKm(enRuta).toFixed(1)} km en línea recta</>}
                  </span>
                </h2>
                <div className="flex gap-1">
                  <Boton
                    variante="fantasma"
                    className="h-8 text-xs"
                    disabled={enRuta.length < 3}
                    title="Mantiene la primera parada y ordena el resto yendo siempre al más cercano"
                    onClick={() => setRuta(sugerirOrdenPorCercania(enRuta).map((t) => t.id))}
                  >
                    Ordenar por cercanía
                  </Boton>
                  <Boton variante="fantasma" className="h-8 text-xs" disabled={enRuta.length === 0} onClick={() => setRuta([])}>
                    Vaciar
                  </Boton>
                </div>
              </div>
              {enRuta.length === 0 ? (
                <p className="py-6 text-center text-sm text-slate-500">Todavía no hay paradas. Agregá trabajos desde el mapa o la lista de abajo.</p>
              ) : (
                <ListaRuta trabajos={enRuta} alCambiar={setRuta} seleccionado={seleccionado} alElegir={setSeleccionado} />
              )}
            </Tarjeta>
          )}

          <Tarjeta>
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 p-3">
              <Filtros f={filtros} alCambiar={setFiltros} />
              {ruta && fuera.length > 0 && (
                <Boton variante="secundario" className="h-8 text-xs" onClick={() => setRuta([...enRuta.map((t) => t.id), ...fuera.map((t) => t.id)])}>
                  Agregar todos ({fuera.length})
                </Boton>
              )}
            </div>
            {cargando && datos.length === 0 ? (
              <Cargando />
            ) : (ruta ? fuera : visibles).length === 0 ? (
              <Vacio titulo={ruta ? 'Todos los trabajos están en la ruta' : 'No hay trabajos pendientes'} detalle={datos.length && !ruta ? 'Probá quitando filtros.' : undefined} />
            ) : (
              <ul className="max-h-[560px] divide-y divide-slate-100 overflow-y-auto">
                {(ruta ? fuera : visibles).map((t) => (
                  <li
                    key={t.id}
                    onClick={() => (ruta ? setSeleccionado(t.id) : (setSeleccionado(t.id), setAbierto(t)))}
                    className={`flex cursor-pointer items-center gap-3 px-3 py-2.5 transition hover:bg-slate-50 ${seleccionado === t.id ? 'bg-marca-claro/40' : ''}`}
                  >
                    {ruta ? (
                      <button
                        type="button"
                        aria-label={`Agregar PIT ${t.nroPit} a la ruta`}
                        onClick={(e) => {
                          e.stopPropagation()
                          setRuta([...enRuta.map((x) => x.id), t.id])
                        }}
                        className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full border-2 border-dashed border-marca text-lg font-bold leading-none text-marca hover:bg-marca hover:text-white"
                      >
                        +
                      </button>
                    ) : (
                      <span
                        className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-full text-sm font-bold ${t.ordenRuta != null ? 'bg-marca text-white' : 'bg-slate-100 text-slate-400'}`}
                        title={t.ordenRuta != null ? `Parada ${t.ordenRuta}` : 'Sin orden'}
                      >
                        {t.ordenRuta ?? '–'}
                      </span>
                    )}
                    <div className="min-w-0 flex-1">
                      <div className="truncate text-sm font-medium">{t.direccion}</div>
                      <div className="flex flex-wrap items-center gap-1 text-xs text-slate-500">
                        PIT {t.nroPit} · {t.tipoPedido || t.servicio} · vence {fmtFechaHora(t.vencimiento)}
                      </div>
                      <div className="mt-1 flex flex-wrap gap-1">
                        <InsigniaUrgencia t={t} />
                        <InsigniaAusente t={t} />
                        {t.pitOrigen && <Insignia>Reinspección</Insignia>}
                      </div>
                    </div>
                    {!ruta ? (
                      <select
                        aria-label="Importancia"
                        className="campo h-8 text-xs"
                        value={t.importancia}
                        onClick={(e) => e.stopPropagation()}
                        onChange={(e) => void importancia(t, e.target.value as Importancia)}
                      >
                        <option value="ALTA">Alta</option>
                        <option value="MEDIA">Media</option>
                        <option value="BAJA">Baja</option>
                      </select>
                    ) : (
                      <InsigniaImportancia i={t.importancia} />
                    )}
                  </li>
                ))}
              </ul>
            )}
          </Tarjeta>
        </div>

        <div className="xl:sticky xl:top-4 xl:self-start">
          <Mapa puntos={puntos} seleccionado={seleccionado} alTocar={tocarEnMapa} className="h-[420px] xl:h-[calc(100vh-8rem)]" />
          <p className="mt-2 text-xs text-slate-500">
            Colores: <span className="font-medium text-vencido">rojo</span> vencido · <span className="font-medium text-pronto">ámbar</span> vence en 48 h ·{' '}
            <span className="font-medium text-plazo">verde</span> en plazo · <span className="font-medium text-marca">azul con número</span> parada de la ruta · borde punteado: cliente ausente.
            {rutaActual.length > 0 && !ruta && <> Última actualización de la ruta: {fmtFecha(rutaActual[0].rutaActualizada)}.</>}
          </p>
        </div>
      </div>

      {confirmarQuitar && (
        <Modal
          titulo="¿Quitar la ruta?"
          alCerrar={() => setConfirmarQuitar(false)}
          acciones={
            <>
              <Boton variante="fantasma" onClick={() => setConfirmarQuitar(false)}>
                Cancelar
              </Boton>
              <Boton variante="peligro" cargando={guardando} onClick={() => void quitar()}>
                Quitar ruta
              </Boton>
            </>
          }
        >
          Los {rutaActual.length} trabajos quedan sin orden y {inspector?.nombre ?? 'el inspector'} va a poder armar su propia ruta desde el celular.
        </Modal>
      )}

      {abierto && !ruta && <DetalleTrabajo trabajo={abierto} inspector={inspector} alCerrar={() => setAbierto(null)} />}
    </>
  )
}
