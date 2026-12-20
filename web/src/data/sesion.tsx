import { onAuthStateChanged, sendPasswordResetEmail, signInWithEmailAndPassword, signOut, type User } from 'firebase/auth'
import { doc, getDoc } from 'firebase/firestore'
import { FirebaseError } from 'firebase/app'
import { createContext, useContext, useEffect, useRef, useState, type ReactNode } from 'react'
import { auth, COL, db } from '../lib/firebase'
import { aUsuario } from '../lib/mapeos'
import type { Usuario } from '../lib/tipos'

interface Sesion {
  cargando: boolean
  usuario: Usuario | null
  /** Motivo por el que se cerró la sesión automáticamente (por ejemplo, no es supervisor). */
  aviso: string | null
  ingresar(email: string, clave: string): Promise<void>
  recuperarClave(email: string): Promise<void>
  salir(): Promise<void>
}

const SesionContext = createContext<Sesion | null>(null)

export class ErrorIngreso extends Error {}

/** Solo los supervisores entran a la web. Igual que en la app, sin perfil no hay acceso. */
async function cargarPerfil(user: User): Promise<Usuario> {
  const snap = await getDoc(doc(db, COL.usuarios, user.uid))
  const perfil = snap.exists() ? aUsuario(snap) : null
  if (!perfil) throw new ErrorIngreso('Tu usuario no tiene un perfil cargado. Pedile al administrador que lo dé de alta.')
  if (perfil.rol !== 'SUPERVISOR') {
    throw new ErrorIngreso('El módulo web es solo para supervisores. Inspectores y dibujantes usan la app del celular.')
  }
  return perfil
}

export function mensajeError(e: unknown): string {
  if (e instanceof ErrorIngreso) return e.message
  if (e instanceof FirebaseError) {
    switch (e.code) {
      case 'auth/invalid-credential':
      case 'auth/wrong-password':
      case 'auth/user-not-found':
      case 'auth/invalid-email':
        return 'Email o contraseña incorrectos.'
      case 'auth/too-many-requests':
        return 'Demasiados intentos. Esperá unos minutos y volvé a probar.'
      case 'auth/network-request-failed':
      case 'unavailable':
        return 'Sin conexión. Revisá tu internet y volvé a intentar.'
      case 'auth/user-disabled':
        return 'Tu usuario está deshabilitado.'
      case 'permission-denied':
        return 'No tenés permiso para esta acción.'
    }
  }
  console.error(e)
  return 'Ocurrió un error inesperado. Volvé a intentar.'
}

export function SesionProvider({ children }: { children: ReactNode }) {
  const [cargando, setCargando] = useState(true)
  const [usuario, setUsuario] = useState<Usuario | null>(null)
  const [aviso, setAviso] = useState<string | null>(null)
  // Mientras ingresar() valida el perfil, el listener no lo hace de nuevo (evita doble lectura y doble aviso).
  const ingresando = useRef(false)

  useEffect(
    () =>
      onAuthStateChanged(auth, async (user) => {
        if (ingresando.current) return
        if (!user) {
          setUsuario(null)
          setCargando(false)
          return
        }
        try {
          setUsuario(await cargarPerfil(user))
        } catch (e) {
          setAviso(mensajeError(e))
          setUsuario(null)
          await signOut(auth)
        } finally {
          setCargando(false)
        }
      }),
    [],
  )

  const valor: Sesion = {
    cargando,
    usuario,
    aviso,
    async ingresar(email, clave) {
      setAviso(null)
      ingresando.current = true
      try {
        const cred = await signInWithEmailAndPassword(auth, email.trim(), clave)
        try {
          setUsuario(await cargarPerfil(cred.user))
        } catch (e) {
          await signOut(auth)
          throw e
        }
      } finally {
        ingresando.current = false
        setCargando(false)
      }
    },
    async recuperarClave(email) {
      await sendPasswordResetEmail(auth, email.trim())
    },
    async salir() {
      setAviso(null)
      await signOut(auth)
    },
  }

  return <SesionContext.Provider value={valor}>{children}</SesionContext.Provider>
}

// eslint-disable-next-line react-refresh/only-export-components
export function useSesion(): Sesion {
  const s = useContext(SesionContext)
  if (!s) throw new Error('useSesion fuera de SesionProvider')
  return s
}

/** Usuario logueado; solo se usa dentro de las rutas protegidas. */
// eslint-disable-next-line react-refresh/only-export-components
export function useSupervisor(): Usuario {
  const { usuario } = useSesion()
  if (!usuario) throw new Error('Sin sesión')
  return usuario
}
