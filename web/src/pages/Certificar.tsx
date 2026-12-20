import { endOfDay, startOfDay } from 'date-fns'
import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAvisos } from '../components/avisos'
import { BarraFiltrosRealizados } from '../components/BarraFiltros'
import { DetalleTrabajo } from '../components/DetalleTrabajo'
import { EntradaRango, type Rango } from '../components/FiltroFechas'
import { TablaRealizados } from '../components/TablaRealizados'
import { Boton, Cargando, Encabezado, ErrorCaja, Kpi, Modal, Segmentado, Tarjeta, Vacio } from '../components/ui'
import { certificar, nuevoIdCertificacion } from '../data/acciones'
import { useCertificaciones, useRealizados } from '../data/consultas'
import { mensajeError, useSupervisor } from '../data/sesion'
import { useListaUsuarios } from '../data/usuarios'
import { descargarPlanilla } from '../lib/excel'
import { aInputFecha, desdeInputFecha, enPlazo, fmtFecha, fmtFechaLarga, periodoCierreSugerido } from '../lib/fechas'
import { FILTROS_VACIOS, filtrarRealizados } from '../lib/filtros'
import type { Realizado, TipoCertificacion } from '../lib/tipos'

export function Certificar() {
  const [tipo, setTipo] = useState<TipoCertificacion>('DIARIA')
  return (
    <>
      <Encabezado
        titulo="Certificar trabajos"
        detalle="Elegí los trabajos realizados, certificalos y descargá el Excel. Cada certificación queda guardada en el historial."
        acciones={
          <Segmentado<TipoCertificacion>
            valor={tipo}
            alCambiar={setTipo}
            opciones={[
              { valor: 'DIARIA', texto: 'Diaria' },
              { valor: 'MENSUAL', texto: 'Cierre de período' },
            ]}
          />
        }
      />
      {tipo === 'DIARIA' ? <PanelCertificacion key="d" tipo="DIARIA" /> : <PanelCertificacion key="m" tipo="MENSUAL" />}
    </>
  )
}

function useRangoInicial(tipo: TipoCertificacion): Rango | null {
  const { datos, cargando } = useCertificaciones(50)
  return useMemo(() => {
    const ahora = new Date()
    if (tipo === 'DIARIA') return { preset: 'rango', inicio: startOfDay(ahora), fin: endOfDay(ahora) }
    if (cargando) return null
    // Cierre: desde el día siguiente al último cierre vigente hasta hoy (la fecha de cierre la elige el supervisor).
    const ultimo = datos.find((c) => c.tipo === 'MENSUAL' && !c.anulada)
    const { desde } = periodoCierreSugerido(ultimo?.hasta ?? null, ahora)
    return { preset: 'rango', inicio: desde > ahora ? startOfDay(ahora) : desde, fin: endOfDay(ahora) }
  }, [tipo, datos, cargando])
}

function PanelCertificacion({ tipo }: { tipo: TipoCertificacion }) {
  const inicial = useRangoInicial(tipo)
  if (!inicial) return <Cargando />
  return <PanelConRango tipo={tipo} inicial={inicial} />
}

function PanelConRango({ tipo, inicial }: { tipo: TipoCertificacion; inicial: Rango }) {
  const yo = useSupervisor()
  const avisar = useAvisos()
  const { porId, inspectores } = useListaUsuarios()
  const [rango, setRango] = useState<Rango>(inicial)
  const [filtros, setFiltros] = useState(FILTROS_VACIOS)
  const [verCertificados, setVerCertificados] = useState(false)
  // Diaria: el supervisor marca los que certifica. Cierre: van todos, salvo los que destilde.
  const [marcados, setMarcados] = useState<Set<string>>(new Set())
  const [excluidos, setExcluidos] = useState<Set<string>>(new Set())
  const [confirmar, setConfirmar] = useState(false)
  const [procesando, setProcesando] = useState(false)
  const [idPendiente, setIdPendiente] = useState<string | null>(null)
  const [abierto, setAbierto] = useState<Realizado | null>(null)

  const { datos, cargando, error } = useRealizados(rango.inicio, rango.fin)
  const yaCertificado = (r: Realizado) => (tipo === 'DIARIA' ? r.trabajo.certificacionDiariaId : r.trabajo.certificacionMensualId) != null
  const certificables = useMemo(() => datos.filter((r) => !yaCertificado(r)), [datos, tipo]) // eslint-disable-line react-hooks/exhaustive-deps
  const certificados = datos.length - certificables.length
  const lista = useMemo(
    () => filtrarRealizados(verCertificados ? datos : certificables, filtros, porId),
    [verCertificados, datos, certificables, filtros, porId],
  )

  const seleccion = useMemo(() => {
    const ids = new Set(certificables.map((r) => r.trabajo.id))
    if (tipo === 'DIARIA') return new Set([...marcados].filter((x) => ids.has(x)))
    return new Set([...ids].filter((x) => !excluidos.has(x)))
  }, [tipo, marcados, excluidos, certificables])

  function cambiarSeleccion(s: Set<string>) {
    if (tipo === 'DIARIA') setMarcados(s)
    else setExcluidos(new Set(certificables.map((r) => r.trabajo.id).filter((x) => !s.has(x))))
  }

  const aCertificar = certificables.filter((r) => seleccion.has(r.trabajo.id))
  const aprobados = aCertificar.filter((r) => r.resultado.veredicto === 'APROBADO').length
  const fueraPlazo = aCertificar.filter((r) => !enPlazo(r.trabajo.vencimiento, r.resultado.fecha)).length

  async function ejecutar() {
    setProcesando(true)
    // El id se reutiliza si hay que reintentar, así no se duplica la certificación.
    const id = idPendiente ?? nuevoIdCertificacion()
    setIdPendiente(id)
    const desde = startOfDay(rango.inicio)
    const hasta = endOfDay(rango.fin)
    let fecha: Date
    try {
      fecha = await certificar({ id, tipo, desde, hasta, realizados: aCertificar, supervisor: yo })
    } catch (e) {
      avisar(`No se pudo certificar: ${mensajeError(e)} Podés volver a intentar.`, 'error')
      setProcesando(false)
      return
    }
    setIdPendiente(null)
    setConfirmar(false)
    setMarcados(new Set())
    setExcluidos(new Set())
    try {
      await descargarPlanilla({ tipo, desde, hasta, realizados: aCertificar, usuarios: porId, generadoPor: yo.nombre, certificacionId: id, fechaCertificacion: fecha })
      avisar(`Certificados ${aCertificar.length} trabajos. Se descargó el Excel.`)
    } catch (e) {
      console.error(e)
      avisar('Se certificó, pero no se pudo descargar el Excel. Descargalo desde Certificaciones.', 'error')
    } finally {
      setProcesando(false)
    }
  }

  const etiquetaPeriodo =
    tipo === 'DIARIA' ? fmtFechaLarga(rango.inicio) : `${fmtFecha(rango.inicio)} al ${fmtFecha(rango.fin)} (cierre)`

  return (
    <>
      <Tarjeta className="mb-4 p-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          {tipo === 'DIARIA' ? (
            <label className="flex items-center gap-2 text-sm text-slate-700">
              Día
              <input
                type="date"
                className="campo"
                value={aInputFecha(rango.inicio)}
                max={aInputFecha(new Date())}
                onChange={(e) => {
                  const d = desdeInputFecha(e.target.value)
                  if (d) setRango({ preset: 'rango', inicio: startOfDay(d), fin: endOfDay(d) })
                }}
              />
            </label>
          ) : (
            <div className="flex flex-col gap-1">
              <EntradaRango valor={rango} alCambiar={setRango} etiquetas={['Desde', 'Fecha de cierre']} />
              <p className="text-xs text-slate-500">"Desde" arranca el día siguiente al último cierre. Ajustá la fecha de cierre a la que corresponda este mes.</p>
            </div>
          )}
          <Boton onClick={() => setConfirmar(true)} disabled={aCertificar.length === 0}>
            Certificar y exportar ({aCertificar.length})
          </Boton>
        </div>
      </Tarjeta>

      <div className="mb-4 grid grid-cols-2 gap-3 md:grid-cols-4">
        <Kpi titulo="Realizados en el período" valor={datos.length} />
        <Kpi titulo="Sin certificar" valor={certificables.length} tono="ambar" />
        <Kpi titulo="Ya certificados" valor={certificados} tono="verde" />
        <Kpi titulo="Seleccionados" valor={aCertificar.length} />
      </div>

      <Tarjeta>
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 p-3">
          <BarraFiltrosRealizados f={filtros} alCambiar={setFiltros} inspectores={inspectores} mostrarCert={false} />
          {certificados > 0 && (
            <label className="flex items-center gap-1.5 text-sm text-slate-700">
              <input type="checkbox" className="h-4 w-4 accent-marca" checked={verCertificados} onChange={(e) => setVerCertificados(e.target.checked)} />
              Mostrar ya certificados ({certificados})
            </label>
          )}
        </div>
        {error ? (
          <div className="p-4">
            <ErrorCaja mensaje={error} />
          </div>
        ) : cargando && datos.length === 0 ? (
          <Cargando />
        ) : lista.length === 0 ? (
          <Vacio
            titulo={datos.length && !certificables.length ? 'Todo lo de este período ya está certificado' : 'No hay trabajos realizados para certificar'}
            detalle={datos.length && !certificables.length ? undefined : 'Probá con otra fecha o quitando filtros.'}
          />
        ) : (
          <TablaRealizados
            realizados={lista}
            usuarios={porId}
            seleccion={seleccion}
            alCambiarSeleccion={(s) => {
              // Los ya certificados no se pueden volver a seleccionar.
              const certificablesIds = new Set(certificables.map((r) => r.trabajo.id))
              cambiarSeleccion(new Set([...s].filter((x) => certificablesIds.has(x))))
            }}
            alAbrir={setAbierto}
          />
        )}
      </Tarjeta>

      {confirmar && (
        <Modal
          titulo={tipo === 'DIARIA' ? 'Confirmar certificación diaria' : 'Confirmar cierre de período'}
          alCerrar={() => !procesando && setConfirmar(false)}
          acciones={
            <>
              <Boton variante="fantasma" disabled={procesando} onClick={() => setConfirmar(false)}>
                Cancelar
              </Boton>
              <Boton cargando={procesando} onClick={() => void ejecutar()}>
                {idPendiente ? 'Reintentar' : 'Certificar y descargar Excel'}
              </Boton>
            </>
          }
        >
          <p className="mb-3">
            Vas a certificar <b>{aCertificar.length} trabajos</b> del período <b>{etiquetaPeriodo}</b>.
          </p>
          <ul className="mb-3 list-inside list-disc text-slate-600">
            <li>
              {aprobados} aprobados y {aCertificar.length - aprobados} rechazados
            </li>
            {fueraPlazo > 0 && <li className="text-vencido">{fueraPlazo} se inspeccionaron fuera de plazo</li>}
            {tipo === 'MENSUAL' && excluidos.size > 0 && <li>{seleccion.size < certificables.length ? certificables.length - seleccion.size : 0} trabajos del período quedan afuera porque los destildaste</li>}
          </ul>
          <p className="text-slate-500">
            Quedan marcados como certificados a tu nombre ({yo.nombre}) y no se pueden volver a certificar en otra {tipo === 'DIARIA' ? 'certificación diaria' : 'certificación de cierre'}. Si te equivocás, la podés anular desde{' '}
            <Link to="/certificaciones" className="text-marca hover:underline">
              Certificaciones
            </Link>
            .
          </p>
        </Modal>
      )}

      {abierto && (
        <DetalleTrabajo trabajo={abierto.trabajo} resultado={abierto.resultado} inspector={porId.get(abierto.resultado.inspectorId)} alCerrar={() => setAbierto(null)} />
      )}
    </>
  )
}
