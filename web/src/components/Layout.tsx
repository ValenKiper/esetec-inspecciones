import { NavLink, Outlet } from 'react-router-dom'
import { useSesion, useSupervisor } from '../data/sesion'
import { ZONA_TEXTO } from '../lib/tipos'

const ICONOS = {
  realizados: 'M9 12.75 11.25 15 15 9.75M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0Z',
  inspectores:
    'M15 19.128a9.38 9.38 0 0 0 2.625.372 9.337 9.337 0 0 0 4.121-.952 4.125 4.125 0 0 0-7.533-2.493M15 19.128v-.003c0-1.113-.285-2.16-.786-3.07M15 19.128v.106A12.318 12.318 0 0 1 8.624 21c-2.331 0-4.512-.645-6.374-1.766l-.001-.109a6.375 6.375 0 0 1 11.964-3.07M12 6.375a3.375 3.375 0 1 1-6.75 0 3.375 3.375 0 0 1 6.75 0Zm8.25 2.25a2.625 2.625 0 1 1-5.25 0 2.625 2.625 0 0 1 5.25 0Z',
  certificar:
    'M9 12h3.75M9 15h3.75M9 18h3.75m3 .75H18a2.25 2.25 0 0 0 2.25-2.25V6.108c0-1.135-.845-2.098-1.976-2.192a48.424 48.424 0 0 0-1.123-.08m-5.801 0c-.065.21-.1.433-.1.664 0 .414.336.75.75.75h4.5a.75.75 0 0 0 .75-.75 2.25 2.25 0 0 0-.1-.664m-5.8 0A2.251 2.251 0 0 1 13.5 2.25H15c1.012 0 1.867.668 2.15 1.586m-5.8 0c-.376.023-.75.05-1.124.08C9.095 4.01 8.25 4.973 8.25 6.108V8.25m0 0H4.875c-.621 0-1.125.504-1.125 1.125v11.25c0 .621.504 1.125 1.125 1.125h9.75c.621 0 1.125-.504 1.125-1.125V9.375c0-.621-.504-1.125-1.125-1.125H8.25ZM6.75 12h.008v.008H6.75V12Zm0 3h.008v.008H6.75V15Zm0 3h.008v.008H6.75V18Z',
  historial: 'M12 6v6h4.5m4.5 0a9 9 0 1 1-18 0 9 9 0 0 1 18 0Z',
}

function Item({ a, icono, texto }: { a: string; icono: keyof typeof ICONOS; texto: string }) {
  return (
    <NavLink
      to={a}
      className={({ isActive }) =>
        `flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition ${isActive ? 'bg-white/15 text-white' : 'text-blue-100 hover:bg-white/10 hover:text-white'}`
      }
    >
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.6} className="h-5 w-5 shrink-0">
        <path strokeLinecap="round" strokeLinejoin="round" d={ICONOS[icono]} />
      </svg>
      {texto}
    </NavLink>
  )
}

export function Layout() {
  const yo = useSupervisor()
  const { salir } = useSesion()
  return (
    <div className="flex h-full">
      <aside className="flex w-60 shrink-0 flex-col bg-marca px-3 py-5 text-white">
        <div className="mb-8 flex items-center gap-2.5 px-2">
          <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-white">
            <svg viewBox="0 0 32 32" className="h-6 w-6">
              <path d="M9 16.5l4.5 4.5L23 11.5" fill="none" stroke="#0B3B8F" strokeWidth="3.4" strokeLinecap="round" strokeLinejoin="round" />
            </svg>
          </div>
          <div>
            <div className="font-semibold leading-tight">InspecTrack</div>
            <div className="text-xs text-blue-200">Supervisores</div>
          </div>
        </div>
        <nav className="flex flex-col gap-1">
          <Item a="/realizados" icono="realizados" texto="Trabajos realizados" />
          <Item a="/inspectores" icono="inspectores" texto="Inspectores y rutas" />
          <Item a="/certificar" icono="certificar" texto="Certificar" />
          <Item a="/certificaciones" icono="historial" texto="Certificaciones" />
        </nav>
        <div className="mt-auto border-t border-white/15 px-2 pt-4">
          <div className="truncate text-sm font-medium">{yo.nombre}</div>
          <div className="mb-3 text-xs text-blue-200">Supervisor · {ZONA_TEXTO[yo.zona]}</div>
          <button onClick={() => void salir()} className="text-sm text-blue-100 hover:text-white hover:underline">
            Cerrar sesión
          </button>
        </div>
      </aside>
      <main className="min-w-0 flex-1 overflow-y-auto">
        <div className="mx-auto max-w-[1400px] px-6 py-6 lg:px-8">
          <Outlet />
        </div>
      </main>
    </div>
  )
}
