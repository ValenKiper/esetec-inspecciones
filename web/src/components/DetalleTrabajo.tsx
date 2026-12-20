import type { ReactNode } from 'react'
import { enPlazo, fmtFecha, fmtFechaHora } from '../lib/fechas'
import type { Resultado, Trabajo, Usuario } from '../lib/tipos'
import { InsigniaAusente, InsigniaEstado, InsigniaImportancia, InsigniasCertificacion, InsigniaUrgencia, InsigniaVeredicto } from './insignias'
import { Insignia, Panel } from './ui'

/** Solo se enlazan URLs https (fotos de Storage, CAD): nunca javascript: u otras. */
function seguro(url: string | null): string | null {
  return url && /^https:\/\//i.test(url) ? url : null
}

function Dato({ k, v }: { k: string; v: ReactNode }) {
  return (
    <div className="grid grid-cols-[9rem_1fr] gap-2 py-1.5 text-sm">
      <dt className="text-slate-500">{k}</dt>
      <dd className="text-slate-900">{v || '—'}</dd>
    </div>
  )
}

export function DetalleTrabajo({
  trabajo: t,
  resultado: r,
  inspector,
  alCerrar,
}: {
  trabajo: Trabajo
  resultado?: Resultado
  inspector?: Usuario
  alCerrar: () => void
}) {
  const mapsUrl =
    t.latitud != null && t.longitud != null
      ? `https://www.google.com/maps/search/?api=1&query=${t.latitud},${t.longitud}`
      : `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent([t.direccion, t.partido].filter(Boolean).join(', '))}`
  return (
    <Panel titulo={`PIT ${t.nroPit}`} alCerrar={alCerrar}>
      <div className="mb-4 flex flex-wrap gap-1.5">
        <InsigniaEstado t={t} />
        {t.estado === 'PENDIENTE' && <InsigniaUrgencia t={t} />}
        <InsigniaImportancia i={t.importancia} />
        <InsigniaAusente t={t} />
        <InsigniasCertificacion t={t} />
      </div>

      <h3 className="mb-1 text-xs font-semibold uppercase tracking-wide text-slate-500">Pedido</h3>
      <dl className="mb-5 divide-y divide-slate-100">
        <Dato k="Servicio" v={t.servicio} />
        <Dato k="Tipo de pedido" v={t.tipoPedido} />
        <Dato k="PIT origen" v={t.pitOrigen} />
        <Dato
          k="Dirección"
          v={
            <a className="text-marca hover:underline" href={mapsUrl} target="_blank" rel="noreferrer">
              {t.direccion}
            </a>
          }
        />
        <Dato k="Entre calles" v={t.entreCalles} />
        <Dato k="Partido" v={t.partido} />
        <Dato k="Cliente" v={t.cliente} />
        <Dato k="N° cliente" v={t.nroCliente} />
        <Dato k="Teléfonos" v={t.telefonos.join(' · ')} />
        <Dato k="Representante" v={t.representanteTecnico} />
        <Dato k="Vencimiento" v={fmtFechaHora(t.vencimiento)} />
        <Dato k="Inspector" v={inspector?.nombre ?? r?.inspectorNombre} />
        {t.ordenRuta != null && (
          <Dato k="Orden en ruta" v={`${t.ordenRuta}º (armada por ${t.rutaDefinidaPor === 'SUPERVISOR' ? 'el supervisor' : 'el inspector'})`} />
        )}
      </dl>

      {r && (
        <>
          <h3 className="mb-1 text-xs font-semibold uppercase tracking-wide text-slate-500">Inspección</h3>
          <dl className="mb-5 divide-y divide-slate-100">
            <Dato k="Veredicto" v={<InsigniaVeredicto v={r.veredicto} />} />
            <Dato k="Fecha" v={fmtFechaHora(r.fecha)} />
            <Dato
              k="Plazo"
              v={enPlazo(t.vencimiento, r.fecha) ? <Insignia tono="verde">En plazo</Insignia> : <Insignia tono="rojo">Fuera de plazo</Insignia>}
            />
            <Dato k="Observaciones" v={<span className="whitespace-pre-wrap">{r.observaciones}</span>} />
          </dl>
          {r.fotos.length > 0 && (
            <>
              <h3 className="mb-2 text-xs font-semibold uppercase tracking-wide text-slate-500">Fotos ({r.fotos.length})</h3>
              <div className="mb-5 grid grid-cols-3 gap-2">
                {r.fotos.map((f) =>
                  seguro(f.url) ? (
                    <a key={f.nombre} href={seguro(f.url)!} target="_blank" rel="noreferrer" className="block aspect-square overflow-hidden rounded-lg bg-slate-100">
                      <img src={seguro(f.url)!} alt={f.nombre} loading="lazy" className="h-full w-full object-cover transition hover:scale-105" />
                    </a>
                  ) : (
                    <div key={f.nombre} className="flex aspect-square items-center justify-center rounded-lg bg-slate-100 p-2 text-center text-xs text-slate-500">
                      Subiendo desde el celular…
                    </div>
                  ),
                )}
              </div>
            </>
          )}
        </>
      )}

      {(t.dibujanteNombre || t.cadUrl) && (
        <>
          <h3 className="mb-1 text-xs font-semibold uppercase tracking-wide text-slate-500">Dibujo</h3>
          <dl className="divide-y divide-slate-100">
            <Dato k="Dibujante" v={t.dibujanteNombre} />
            <Dato
              k="Archivo CAD"
              v={
                seguro(t.cadUrl) && (
                  <a className="text-marca hover:underline" href={seguro(t.cadUrl)!} target="_blank" rel="noreferrer">
                    Abrir
                  </a>
                )
              }
            />
          </dl>
        </>
      )}
      {(t.certificacionDiariaId || t.certificacionMensualId) && (
        <p className="mt-5 text-xs text-slate-500">
          {t.certificacionDiariaId && <>Certificado (diaria) el {fmtFecha(t.fechaCertificacionDiaria)}. </>}
          {t.certificacionMensualId && <>Certificado (cierre) el {fmtFecha(t.fechaCertificacionMensual)}.</>}
        </p>
      )}
    </Panel>
  )
}
