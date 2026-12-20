import { useState, type FormEvent } from 'react'
import { mensajeError, useSesion } from '../data/sesion'
import { configuracionCompleta } from '../lib/firebase'
import { Boton, ErrorCaja } from '../components/ui'

export function Login() {
  const { ingresar, recuperarClave, aviso } = useSesion()
  const [email, setEmail] = useState('')
  const [clave, setClave] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [info, setInfo] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  async function enviar(e: FormEvent) {
    e.preventDefault()
    setError(null)
    setInfo(null)
    setEnviando(true)
    try {
      await ingresar(email, clave)
    } catch (err) {
      setError(mensajeError(err))
    } finally {
      setEnviando(false)
    }
  }

  async function recuperar() {
    setError(null)
    setInfo(null)
    if (!email.trim()) {
      setError('Escribí tu email y volvé a tocar "Olvidé mi contraseña".')
      return
    }
    try {
      await recuperarClave(email)
      setInfo('Si el email está registrado, te llega un correo para cambiar la contraseña.')
    } catch (err) {
      setError(mensajeError(err))
    }
  }

  return (
    <div className="flex min-h-full items-center justify-center bg-gradient-to-br from-marca to-marca-oscuro p-4">
      <div className="w-full max-w-sm rounded-2xl bg-white p-8 shadow-2xl">
        <div className="mb-6 flex items-center gap-3">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-marca">
            <svg viewBox="0 0 32 32" className="h-7 w-7">
              <path d="M9 16.5l4.5 4.5L23 11.5" fill="none" stroke="#fff" strokeWidth="3.4" strokeLinecap="round" strokeLinejoin="round" />
            </svg>
          </div>
          <div>
            <h1 className="text-xl font-semibold">InspecTrack</h1>
            <p className="text-sm text-slate-500">Módulo web para supervisores</p>
          </div>
        </div>
        {!configuracionCompleta && (
          <div className="mb-4">
            <ErrorCaja mensaje="Falta la configuración de Firebase (archivo .env.local). Ver web/README.md." />
          </div>
        )}
        <form onSubmit={enviar} className="flex flex-col gap-4">
          <label className="flex flex-col gap-1.5 text-sm font-medium text-slate-700">
            Email
            <input className="campo h-10" type="email" autoComplete="username" required value={email} onChange={(e) => setEmail(e.target.value)} />
          </label>
          <label className="flex flex-col gap-1.5 text-sm font-medium text-slate-700">
            Contraseña
            <input className="campo h-10" type="password" autoComplete="current-password" required value={clave} onChange={(e) => setClave(e.target.value)} />
          </label>
          {(error ?? aviso) && <ErrorCaja mensaje={(error ?? aviso)!} />}
          {info && <div className="rounded-lg bg-plazo-claro px-4 py-3 text-sm text-plazo">{info}</div>}
          <Boton type="submit" cargando={enviando} className="h-10">
            Ingresar
          </Boton>
          <button type="button" onClick={() => void recuperar()} className="text-sm text-marca hover:underline">
            Olvidé mi contraseña
          </button>
        </form>
      </div>
    </div>
  )
}
