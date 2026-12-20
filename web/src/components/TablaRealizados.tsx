import { useEffect, useRef } from 'react'
import { enPlazo, fmtFecha, fmtHora } from '../lib/fechas'
import { nombreInspector } from '../lib/planilla'
import type { Realizado, Usuario } from '../lib/tipos'
import { InsigniaEstado, InsigniasCertificacion, InsigniaVeredicto } from './insignias'
import { Insignia } from './ui'

function CasillaTodos({ marcados, total, alCambiar }: { marcados: number; total: number; alCambiar: (v: boolean) => void }) {
  const ref = useRef<HTMLInputElement>(null)
  useEffect(() => {
    if (ref.current) ref.current.indeterminate = marcados > 0 && marcados < total
  }, [marcados, total])
  return (
    <input
      ref={ref}
      type="checkbox"
      aria-label="Seleccionar todos"
      className="h-4 w-4 accent-marca"
      checked={total > 0 && marcados === total}
      disabled={total === 0}
      onChange={(e) => alCambiar(e.target.checked)}
    />
  )
}

export function TablaRealizados({
  realizados,
  usuarios,
  seleccion,
  alCambiarSeleccion,
  alAbrir,
  mostrarCert = true,
}: {
  realizados: Realizado[]
  usuarios: Map<string, Usuario>
  seleccion?: Set<string>
  alCambiarSeleccion?: (s: Set<string>) => void
  alAbrir: (r: Realizado) => void
  mostrarCert?: boolean
}) {
  const seleccionable = seleccion && alCambiarSeleccion
  const marcados = seleccionable ? realizados.filter((r) => seleccion.has(r.trabajo.id)).length : 0
  return (
    <div className="overflow-x-auto">
      <table className="w-full text-left text-sm">
        <thead className="sticky top-0 z-10 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
          <tr className="border-b border-slate-200">
            {seleccionable && (
              <th className="w-10 px-3 py-2.5">
                <CasillaTodos
                  marcados={marcados}
                  total={realizados.length}
                  alCambiar={(v) => {
                    const s = new Set(seleccion)
                    realizados.forEach((r) => (v ? s.add(r.trabajo.id) : s.delete(r.trabajo.id)))
                    alCambiarSeleccion(s)
                  }}
                />
              </th>
            )}
            <th className="px-3 py-2.5 font-semibold">Fecha</th>
            <th className="px-3 py-2.5 font-semibold">PIT</th>
            <th className="px-3 py-2.5 font-semibold">Dirección</th>
            <th className="px-3 py-2.5 font-semibold">Tipo de pedido</th>
            <th className="px-3 py-2.5 font-semibold">Inspector</th>
            <th className="px-3 py-2.5 font-semibold">Veredicto</th>
            <th className="px-3 py-2.5 font-semibold">Plazo</th>
            <th className="px-3 py-2.5 font-semibold">Estado</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-100">
          {realizados.map((r) => {
            const t = r.trabajo
            const marcado = seleccion?.has(t.id) ?? false
            return (
              <tr
                key={t.id}
                onClick={() => alAbrir(r)}
                className={`cursor-pointer transition hover:bg-slate-50 ${marcado ? 'bg-marca-claro/40' : ''}`}
              >
                {seleccionable && (
                  <td className="px-3 py-2.5" onClick={(e) => e.stopPropagation()}>
                    <input
                      type="checkbox"
                      aria-label={`Seleccionar PIT ${t.nroPit}`}
                      className="h-4 w-4 accent-marca"
                      checked={marcado}
                      onChange={(e) => {
                        const s = new Set(seleccion)
                        if (e.target.checked) s.add(t.id)
                        else s.delete(t.id)
                        alCambiarSeleccion(s)
                      }}
                    />
                  </td>
                )}
                <td className="whitespace-nowrap px-3 py-2.5 tabular-nums">
                  <div>{fmtFecha(r.resultado.fecha)}</div>
                  <div className="text-xs text-slate-500">{fmtHora(r.resultado.fecha)}</div>
                </td>
                <td className="whitespace-nowrap px-3 py-2.5 font-medium">{t.nroPit}</td>
                <td className="max-w-xs px-3 py-2.5">
                  <div className="truncate">{t.direccion}</div>
                  <div className="truncate text-xs text-slate-500">{t.partido}</div>
                </td>
                <td className="max-w-[12rem] truncate px-3 py-2.5 text-slate-600">{t.tipoPedido}</td>
                <td className="whitespace-nowrap px-3 py-2.5">{nombreInspector(r, usuarios)}</td>
                <td className="px-3 py-2.5">
                  <InsigniaVeredicto v={r.resultado.veredicto} />
                </td>
                <td className="px-3 py-2.5">
                  {enPlazo(t.vencimiento, r.resultado.fecha) ? <Insignia tono="verde">En plazo</Insignia> : <Insignia tono="rojo">Fuera</Insignia>}
                </td>
                <td className="px-3 py-2.5">
                  <div className="flex flex-wrap gap-1">
                    <InsigniaEstado t={t} />
                    {mostrarCert && <InsigniasCertificacion t={t} />}
                  </div>
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}
