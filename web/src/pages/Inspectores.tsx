import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { Cargando, Encabezado, ErrorCaja, Insignia, Tarjeta, Vacio } from '../components/ui'
import { usePendientes } from '../data/consultas'
import { useListaUsuarios } from '../data/usuarios'
import { urgencia } from '../lib/fechas'
import { normalizar } from '../lib/filtros'
import type { Trabajo, Zona } from '../lib/tipos'
import { ZONA_TEXTO } from '../lib/tipos'

interface Resumen {
  pendientes: number
  vencidos: number
  pronto: number
  ausentes: number
  ruta: 'SUPERVISOR' | 'INSPECTOR' | null
}

function resumir(trabajos: Trabajo[]): Resumen {
  const ahora = new Date()
  const conRuta = trabajos.filter((t) => t.ordenRuta != null)
  return {
    pendientes: trabajos.length,
    vencidos: trabajos.filter((t) => urgencia(t, ahora) === 'VENCIDO').length,
    pronto: trabajos.filter((t) => urgencia(t, ahora) === 'VENCE_PRONTO').length,
    ausentes: trabajos.filter((t) => t.clienteAusenteFecha).length,
    ruta: conRuta.some((t) => t.rutaDefinidaPor === 'SUPERVISOR') ? 'SUPERVISOR' : conRuta.length ? 'INSPECTOR' : null,
  }
}

export function Inspectores() {
  const { inspectores, cargando: cargandoU, error: errorU } = useListaUsuarios()
  const { datos: pendientes, cargando, error } = usePendientes()
  const [texto, setTexto] = useState('')
  const [zona, setZona] = useState<Zona | ''>('')
  const [orden, setOrden] = useState<'nombre' | 'pendientes' | 'vencidos'>('nombre')

  const porInspector = useMemo(() => {
    const m = new Map<string, Trabajo[]>()
    pendientes.forEach((t) => t.inspectorId && m.set(t.inspectorId, [...(m.get(t.inspectorId) ?? []), t]))
    return m
  }, [pendientes])

  const filas = useMemo(() => {
    const q = normalizar(texto)
    return inspectores
      .filter((u) => (!zona || u.zona === zona) && (!q || normalizar(`${u.nombre} ${u.email ?? ''}`).includes(q)))
      .map((u) => ({ u, r: resumir(porInspector.get(u.id) ?? []) }))
      .sort((a, b) =>
        orden === 'pendientes'
          ? b.r.pendientes - a.r.pendientes
          : orden === 'vencidos'
            ? b.r.vencidos - a.r.vencidos
            : a.u.nombre.localeCompare(b.u.nombre, 'es'),
      )
  }, [inspectores, porInspector, texto, zona, orden])

  const sinAsignar = pendientes.filter((t) => !t.inspectorId).length

  return (
    <>
      <Encabezado
        titulo="Inspectores y rutas"
        detalle={`Elegí un inspector para ver sus trabajos asignados y, si querés, armarle la ruta.${sinAsignar ? ` Hay ${sinAsignar} trabajos pendientes sin inspector.` : ''}`}
      />
      <Tarjeta>
        <div className="flex flex-wrap items-center gap-2 border-b border-slate-200 p-3">
          <input type="search" className="campo w-64" placeholder="Buscar inspector…" value={texto} onChange={(e) => setTexto(e.target.value)} />
          <select aria-label="Zona" className="campo" value={zona} onChange={(e) => setZona(e.target.value as Zona | '')}>
            <option value="">Todas las zonas</option>
            <option value="CAPITAL">Capital</option>
            <option value="PROVINCIA">Provincia</option>
          </select>
          <select aria-label="Ordenar" className="campo" value={orden} onChange={(e) => setOrden(e.target.value as typeof orden)}>
            <option value="nombre">Ordenar por nombre</option>
            <option value="pendientes">Más pendientes primero</option>
            <option value="vencidos">Más vencidos primero</option>
          </select>
        </div>
        {(error ?? errorU) ? (
          <div className="p-4">
            <ErrorCaja mensaje={(error ?? errorU)!} />
          </div>
        ) : (cargando || cargandoU) && filas.length === 0 ? (
          <Cargando />
        ) : filas.length === 0 ? (
          <Vacio titulo="No hay inspectores" detalle={inspectores.length ? 'Probá con otra búsqueda.' : 'Los inspectores se dan de alta en la consola de Firebase.'} />
        ) : (
          <ul className="divide-y divide-slate-100">
            {filas.map(({ u, r }) => (
              <li key={u.id}>
                <Link to={`/inspectores/${u.id}`} className="flex flex-wrap items-center gap-4 px-4 py-3 transition hover:bg-slate-50">
                  <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-marca-claro font-semibold text-marca-texto">
                    {u.nombre
                      .split(/\s+/)
                      .slice(0, 2)
                      .map((p) => p[0])
                      .join('')
                      .toUpperCase()}
                  </div>
                  <div className="min-w-48 flex-1">
                    <div className="font-medium">{u.nombre}</div>
                    <div className="text-xs text-slate-500">
                      {ZONA_TEXTO[u.zona]}
                      {u.email ? ` · ${u.email}` : ''}
                    </div>
                  </div>
                  <div className="flex flex-wrap items-center gap-1.5">
                    <Insignia tono="azul">{r.pendientes} {r.pendientes === 1 ? 'pendiente' : 'pendientes'}</Insignia>
                    {r.vencidos > 0 && <Insignia tono="rojo">{r.vencidos} {r.vencidos === 1 ? 'vencido' : 'vencidos'}</Insignia>}
                    {r.pronto > 0 && <Insignia tono="ambar">{r.pronto} {r.pronto === 1 ? 'vence pronto' : 'vencen pronto'}</Insignia>}
                    {r.ausentes > 0 && <Insignia tono="ambar">{r.ausentes} {r.ausentes === 1 ? 'cliente ausente' : 'clientes ausentes'}</Insignia>}
                    {r.ruta === 'SUPERVISOR' && <Insignia tono="violeta">Ruta del supervisor</Insignia>}
                    {r.ruta === 'INSPECTOR' && <Insignia>Ruta propia</Insignia>}
                  </div>
                  <svg viewBox="0 0 20 20" fill="currentColor" className="h-5 w-5 text-slate-400">
                    <path fillRule="evenodd" d="M7.21 14.77a.75.75 0 0 1 .02-1.06L11.17 10 7.23 6.29a.75.75 0 1 1 1.04-1.08l4.5 4.25a.75.75 0 0 1 0 1.08l-4.5 4.25a.75.75 0 0 1-1.06-.02Z" />
                  </svg>
                </Link>
              </li>
            ))}
          </ul>
        )}
      </Tarjeta>
    </>
  )
}
