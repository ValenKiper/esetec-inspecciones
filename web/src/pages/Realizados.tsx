import { useMemo, useState } from 'react'
import { useAvisos } from '../components/avisos'
import { BarraFiltrosRealizados } from '../components/BarraFiltros'
import { DetalleTrabajo } from '../components/DetalleTrabajo'
import { FiltroFechas, rangoDePreset, type Rango } from '../components/FiltroFechas'
import { TablaRealizados } from '../components/TablaRealizados'
import { Boton, Cargando, Encabezado, ErrorCaja, Kpi, Tarjeta, Vacio } from '../components/ui'
import { useRealizados } from '../data/consultas'
import { useSupervisor } from '../data/sesion'
import { useListaUsuarios } from '../data/usuarios'
import { descargarPlanilla } from '../lib/excel'
import { enPlazo, fmtFecha } from '../lib/fechas'
import { FILTROS_VACIOS, filtrarRealizados } from '../lib/filtros'
import type { Realizado } from '../lib/tipos'

export function Realizados() {
  const yo = useSupervisor()
  const avisar = useAvisos()
  const { porId, inspectores } = useListaUsuarios()
  const [rango, setRango] = useState<Rango>(() => rangoDePreset('hoy'))
  const [filtros, setFiltros] = useState(FILTROS_VACIOS)
  const [abierto, setAbierto] = useState<Realizado | null>(null)
  const [exportando, setExportando] = useState(false)
  const { datos, cargando, error } = useRealizados(rango.inicio, rango.fin)

  const visibles = useMemo(() => filtrarRealizados(datos, filtros, porId), [datos, filtros, porId])
  const aprobados = visibles.filter((r) => r.resultado.veredicto === 'APROBADO').length
  const fuera = visibles.filter((r) => !enPlazo(r.trabajo.vencimiento, r.resultado.fecha)).length

  async function exportar() {
    setExportando(true)
    try {
      await descargarPlanilla({ tipo: null, desde: rango.inicio, hasta: rango.fin, realizados: visibles, usuarios: porId, generadoPor: yo.nombre })
    } catch (e) {
      console.error(e)
      avisar('No se pudo generar el Excel.', 'error')
    } finally {
      setExportando(false)
    }
  }

  return (
    <>
      <Encabezado
        titulo="Trabajos realizados"
        detalle={
          rango.inicio.toDateString() === rango.fin.toDateString()
            ? `Inspecciones del ${fmtFecha(rango.inicio)}`
            : `Inspecciones del ${fmtFecha(rango.inicio)} al ${fmtFecha(rango.fin)}`
        }
        acciones={
          <Boton variante="secundario" onClick={() => void exportar()} cargando={exportando} disabled={visibles.length === 0}>
            Exportar a Excel
          </Boton>
        }
      />
      <div className="mb-4">
        <FiltroFechas valor={rango} alCambiar={setRango} />
      </div>
      <div className="mb-4 grid grid-cols-2 gap-3 md:grid-cols-4">
        <Kpi titulo="Realizados" valor={visibles.length} />
        <Kpi titulo="Aprobados" valor={aprobados} tono="verde" />
        <Kpi titulo="Rechazados" valor={visibles.length - aprobados} tono="rojo" />
        <Kpi titulo="Fuera de plazo" valor={fuera} tono="ambar" />
      </div>
      <Tarjeta>
        <div className="border-b border-slate-200 p-3">
          <BarraFiltrosRealizados f={filtros} alCambiar={setFiltros} inspectores={inspectores} />
        </div>
        {error ? (
          <div className="p-4">
            <ErrorCaja mensaje={error} />
          </div>
        ) : cargando && datos.length === 0 ? (
          <Cargando />
        ) : visibles.length === 0 ? (
          <Vacio titulo="No hay trabajos realizados" detalle={datos.length ? 'Probá quitando filtros.' : 'Probá con otro rango de fechas.'} />
        ) : (
          <TablaRealizados realizados={visibles} usuarios={porId} alAbrir={setAbierto} />
        )}
      </Tarjeta>
      {abierto && (
        <DetalleTrabajo
          trabajo={abierto.trabajo}
          resultado={abierto.resultado}
          inspector={porId.get(abierto.resultado.inspectorId)}
          alCerrar={() => setAbierto(null)}
        />
      )}
    </>
  )
}
