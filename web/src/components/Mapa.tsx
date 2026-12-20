import { AdvancedMarker, APIProvider, Map, Polyline, useMap } from '@vis.gl/react-google-maps'
import { useEffect, useRef } from 'react'
import { urgencia } from '../lib/fechas'
import type { Trabajo } from '../lib/tipos'

const CLAVE = import.meta.env.VITE_GOOGLE_MAPS_API_KEY
const MAP_ID = import.meta.env.VITE_GOOGLE_MAPS_MAP_ID || 'DEMO_MAP_ID'
/** Centro por defecto: AMBA (zona de trabajo de ESETEC). */
const CENTRO = { lat: -34.6037, lng: -58.3816 }

export interface PuntoMapa {
  trabajo: Trabajo
  /** Número a mostrar (orden en la ruta) o null si no está en la ruta. */
  numero: number | null
}

const COLOR_URGENCIA = { VENCIDO: '#c62828', VENCE_PRONTO: '#b26a00', EN_PLAZO: '#2e7d32' }

function Ajustar({ puntos }: { puntos: PuntoMapa[] }) {
  const map = useMap()
  const clave = puntos.map((p) => p.trabajo.id).sort().join('|')
  const ultima = useRef('')
  useEffect(() => {
    // Encuadra solo cuando cambia el conjunto de trabajos, no al reordenar.
    if (!map || clave === ultima.current || puntos.length === 0) return
    ultima.current = clave
    const b = new google.maps.LatLngBounds()
    puntos.forEach((p) => b.extend({ lat: p.trabajo.latitud!, lng: p.trabajo.longitud! }))
    if (puntos.length === 1) {
      map.setCenter(b.getCenter())
      map.setZoom(15)
    } else map.fitBounds(b, 60)
  }, [map, clave, puntos])
  return null
}

export function Mapa({
  puntos,
  seleccionado,
  alTocar,
  className = 'h-[520px]',
}: {
  puntos: PuntoMapa[]
  seleccionado?: string | null
  alTocar?: (t: Trabajo) => void
  className?: string
}) {
  const conUbicacion = puntos.filter((p) => p.trabajo.latitud != null && p.trabajo.longitud != null)
  const sinUbicacion = puntos.length - conUbicacion.length

  if (!CLAVE) {
    return (
      <div className={`flex items-center justify-center rounded-xl border border-dashed border-slate-300 bg-slate-50 p-6 text-center text-sm text-slate-500 ${className}`}>
        El mapa no está configurado (falta VITE_GOOGLE_MAPS_API_KEY). La ruta se puede armar igual desde la lista.
      </div>
    )
  }

  const ruta = conUbicacion
    .filter((p) => p.numero != null)
    .sort((a, b) => a.numero! - b.numero!)
    .map((p) => ({ lat: p.trabajo.latitud!, lng: p.trabajo.longitud! }))

  return (
    <div className={`relative overflow-hidden rounded-xl border border-slate-200 ${className}`}>
      <APIProvider apiKey={CLAVE} language="es" region="AR">
        <Map mapId={MAP_ID} defaultCenter={CENTRO} defaultZoom={11} gestureHandling="greedy" disableDefaultUI={false} clickableIcons={false}>
          <Ajustar puntos={conUbicacion} />
          {ruta.length > 1 && <Polyline path={ruta} strokeColor="#0b3b8f" strokeOpacity={0.7} strokeWeight={3} />}
          {conUbicacion.map(({ trabajo: t, numero }) => {
            const color = COLOR_URGENCIA[urgencia(t)]
            const activo = seleccionado === t.id
            return (
              <AdvancedMarker
                key={t.id}
                position={{ lat: t.latitud!, lng: t.longitud! }}
                title={`PIT ${t.nroPit} · ${t.direccion}`}
                onClick={() => alTocar?.(t)}
                zIndex={activo ? 1000 : numero != null ? 500 - numero : 0}
              >
                <div
                  className={`flex items-center justify-center rounded-full border-2 border-white font-bold text-white shadow-md transition ${activo ? 'scale-125' : ''} ${numero != null ? 'h-8 w-8 text-sm' : 'h-6 w-6 text-[10px]'}`}
                  style={{ background: numero != null ? '#0b3b8f' : color, outline: t.clienteAusenteFecha ? '3px dashed #b26a00' : undefined }}
                >
                  {numero ?? ''}
                </div>
              </AdvancedMarker>
            )
          })}
        </Map>
      </APIProvider>
      {sinUbicacion > 0 && (
        <div className="absolute bottom-2 left-2 rounded-md bg-white/95 px-2.5 py-1 text-xs text-slate-600 shadow">
          {sinUbicacion} trabajo{sinUbicacion > 1 ? 's' : ''} sin ubicación en el mapa
        </div>
      )}
    </div>
  )
}
