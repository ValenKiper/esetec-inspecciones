import type { FiltroCert, FiltrosRealizados } from '../lib/filtros'
import type { Usuario } from '../lib/tipos'

export function BarraFiltrosRealizados({
  f,
  alCambiar,
  inspectores,
  mostrarCert = true,
}: {
  f: FiltrosRealizados
  alCambiar: (f: FiltrosRealizados) => void
  inspectores: Usuario[]
  mostrarCert?: boolean
}) {
  return (
    <div className="flex flex-wrap items-center gap-2">
      <input
        type="search"
        className="campo w-64"
        placeholder="Buscar PIT, dirección, cliente…"
        value={f.texto}
        onChange={(e) => alCambiar({ ...f, texto: e.target.value })}
      />
      <select aria-label="Inspector" className="campo" value={f.inspectorId} onChange={(e) => alCambiar({ ...f, inspectorId: e.target.value })}>
        <option value="">Todos los inspectores</option>
        {inspectores.map((u) => (
          <option key={u.id} value={u.id}>
            {u.nombre}
          </option>
        ))}
      </select>
      <select
        aria-label="Veredicto"
        className="campo"
        value={f.veredicto}
        onChange={(e) => alCambiar({ ...f, veredicto: e.target.value as FiltrosRealizados['veredicto'] })}
      >
        <option value="">Aprobados y rechazados</option>
        <option value="APROBADO">Solo aprobados</option>
        <option value="RECHAZADO">Solo rechazados</option>
      </select>
      <select aria-label="Plazo" className="campo" value={f.plazo} onChange={(e) => alCambiar({ ...f, plazo: e.target.value as FiltrosRealizados['plazo'] })}>
        <option value="">En plazo y fuera</option>
        <option value="en">Solo en plazo</option>
        <option value="fuera">Solo fuera de plazo</option>
      </select>
      {mostrarCert && (
        <select aria-label="Certificación" className="campo" value={f.cert} onChange={(e) => alCambiar({ ...f, cert: e.target.value as FiltroCert })}>
          <option value="todos">Certificados y sin certificar</option>
          <option value="sinDiaria">Sin certificación diaria</option>
          <option value="conDiaria">Con certificación diaria</option>
          <option value="sinCierre">Sin certificar en cierre</option>
          <option value="conCierre">Certificados en cierre</option>
        </select>
      )}
    </div>
  )
}
