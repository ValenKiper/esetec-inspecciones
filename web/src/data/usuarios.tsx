import { createContext, useContext, useMemo, type ReactNode } from 'react'
import type { Usuario } from '../lib/tipos'
import { useUsuarios } from './consultas'

interface Usuarios {
  porId: Map<string, Usuario>
  inspectores: Usuario[]
  cargando: boolean
  error: string | null
}

const Ctx = createContext<Usuarios | null>(null)

/** Una sola escucha de usuarios/ para toda la web (son pocos documentos). */
export function UsuariosProvider({ children }: { children: ReactNode }) {
  const { datos, cargando, error } = useUsuarios()
  const valor = useMemo<Usuarios>(
    () => ({
      porId: new Map(datos.map((u) => [u.id, u])),
      inspectores: datos.filter((u) => u.rol === 'INSPECTOR').sort((a, b) => a.nombre.localeCompare(b.nombre, 'es')),
      cargando,
      error,
    }),
    [datos, cargando, error],
  )
  return <Ctx.Provider value={valor}>{children}</Ctx.Provider>
}

// eslint-disable-next-line react-refresh/only-export-components
export function useListaUsuarios(): Usuarios {
  const v = useContext(Ctx)
  if (!v) throw new Error('useListaUsuarios fuera de UsuariosProvider')
  return v
}
