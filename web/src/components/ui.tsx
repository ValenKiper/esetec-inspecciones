import { useEffect, type ButtonHTMLAttributes, type ReactNode } from 'react'

type Variante = 'primario' | 'secundario' | 'peligro' | 'fantasma'

const VARIANTES: Record<Variante, string> = {
  primario: 'bg-marca text-white hover:bg-marca-oscuro shadow-sm',
  secundario: 'bg-white text-slate-800 border border-slate-300 hover:bg-slate-50 shadow-xs',
  peligro: 'bg-vencido text-white hover:bg-red-800 shadow-sm',
  fantasma: 'text-slate-700 hover:bg-slate-100',
}

export function Boton({
  variante = 'primario',
  cargando,
  className = '',
  children,
  disabled,
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & { variante?: Variante; cargando?: boolean }) {
  return (
    <button
      type="button"
      {...props}
      disabled={disabled || cargando}
      className={`inline-flex h-9 items-center justify-center gap-2 whitespace-nowrap rounded-lg px-3.5 text-sm font-medium transition disabled:cursor-not-allowed disabled:opacity-50 ${VARIANTES[variante]} ${className}`}
    >
      {cargando && <Spinner className="h-4 w-4" />}
      {children}
    </button>
  )
}

export function Spinner({ className = 'h-5 w-5' }: { className?: string }) {
  return (
    <svg className={`animate-spin ${className}`} viewBox="0 0 24 24" fill="none" aria-hidden>
      <circle cx="12" cy="12" r="10" stroke="currentColor" strokeOpacity=".25" strokeWidth="4" />
      <path d="M22 12a10 10 0 0 0-10-10" stroke="currentColor" strokeWidth="4" strokeLinecap="round" />
    </svg>
  )
}

export function Tarjeta({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <div className={`rounded-xl border border-slate-200 bg-white shadow-xs ${className}`}>{children}</div>
}

type Tono = 'gris' | 'azul' | 'verde' | 'rojo' | 'ambar' | 'violeta'
const TONOS: Record<Tono, string> = {
  gris: 'bg-slate-100 text-slate-700',
  azul: 'bg-marca-claro text-marca-texto',
  verde: 'bg-plazo-claro text-plazo',
  rojo: 'bg-vencido-claro text-vencido',
  ambar: 'bg-pronto-claro text-pronto',
  violeta: 'bg-violet-100 text-violet-800',
}

export function Insignia({ tono = 'gris', children, title }: { tono?: Tono; children: ReactNode; title?: string }) {
  return (
    <span title={title} className={`inline-flex items-center gap-1 whitespace-nowrap rounded-full px-2 py-0.5 text-xs font-medium ${TONOS[tono]}`}>
      {children}
    </span>
  )
}

export function Cargando({ texto = 'Cargando…' }: { texto?: string }) {
  return (
    <div className="flex items-center justify-center gap-3 py-16 text-slate-500">
      <Spinner /> {texto}
    </div>
  )
}

export function Vacio({ titulo, detalle }: { titulo: string; detalle?: string }) {
  return (
    <div className="py-16 text-center">
      <p className="font-medium text-slate-700">{titulo}</p>
      {detalle && <p className="mt-1 text-sm text-slate-500">{detalle}</p>}
    </div>
  )
}

export function ErrorCaja({ mensaje }: { mensaje: string }) {
  return <div className="rounded-lg border border-red-200 bg-vencido-claro px-4 py-3 text-sm text-vencido">{mensaje}</div>
}

export function Kpi({ titulo, valor, tono }: { titulo: string; valor: number | string; tono?: 'verde' | 'rojo' | 'ambar' }) {
  const color = tono === 'verde' ? 'text-plazo' : tono === 'rojo' ? 'text-vencido' : tono === 'ambar' ? 'text-pronto' : 'text-slate-900'
  return (
    <Tarjeta className="px-4 py-3">
      <p className="text-xs font-medium uppercase tracking-wide text-slate-500">{titulo}</p>
      <p className={`mt-1 text-2xl font-semibold tabular-nums ${color}`}>{valor}</p>
    </Tarjeta>
  )
}

export function Encabezado({ titulo, detalle, acciones }: { titulo: string; detalle?: ReactNode; acciones?: ReactNode }) {
  return (
    <div className="mb-5 flex flex-wrap items-end justify-between gap-3">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight text-slate-900">{titulo}</h1>
        {detalle && <p className="mt-1 text-sm text-slate-500">{detalle}</p>}
      </div>
      {acciones && <div className="flex flex-wrap items-center gap-2">{acciones}</div>}
    </div>
  )
}

function useEscape(alCerrar: () => void) {
  useEffect(() => {
    const f = (e: KeyboardEvent) => e.key === 'Escape' && alCerrar()
    window.addEventListener('keydown', f)
    return () => window.removeEventListener('keydown', f)
  }, [alCerrar])
}

export function Modal({
  titulo,
  children,
  acciones,
  alCerrar,
}: {
  titulo: string
  children: ReactNode
  acciones: ReactNode
  alCerrar: () => void
}) {
  useEscape(alCerrar)
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4" onMouseDown={alCerrar}>
      <div
        role="dialog"
        aria-modal
        aria-label={titulo}
        className="w-full max-w-lg rounded-xl bg-white shadow-xl"
        onMouseDown={(e) => e.stopPropagation()}
      >
        <div className="border-b border-slate-200 px-5 py-4">
          <h2 className="text-lg font-semibold">{titulo}</h2>
        </div>
        <div className="px-5 py-4 text-sm text-slate-700">{children}</div>
        <div className="flex justify-end gap-2 border-t border-slate-200 px-5 py-3">{acciones}</div>
      </div>
    </div>
  )
}

export function Panel({ titulo, children, alCerrar }: { titulo: ReactNode; children: ReactNode; alCerrar: () => void }) {
  useEscape(alCerrar)
  return (
    <div className="fixed inset-0 z-40 flex justify-end bg-slate-900/30" onMouseDown={alCerrar}>
      <aside
        role="dialog"
        aria-modal
        className="flex h-full w-full max-w-xl flex-col bg-white shadow-xl"
        onMouseDown={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
          <div className="text-lg font-semibold">{titulo}</div>
          <button onClick={alCerrar} className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100" aria-label="Cerrar">
            <svg viewBox="0 0 20 20" className="h-5 w-5" fill="currentColor">
              <path d="M6.28 5.22a.75.75 0 0 0-1.06 1.06L8.94 10l-3.72 3.72a.75.75 0 1 0 1.06 1.06L10 11.06l3.72 3.72a.75.75 0 1 0 1.06-1.06L11.06 10l3.72-3.72a.75.75 0 0 0-1.06-1.06L10 8.94 6.28 5.22Z" />
            </svg>
          </button>
        </div>
        <div className="flex-1 overflow-y-auto px-5 py-4">{children}</div>
      </aside>
    </div>
  )
}

export function Selector<T extends string>({
  valor,
  opciones,
  alCambiar,
  etiqueta,
}: {
  valor: T
  opciones: { valor: T; texto: string }[]
  alCambiar: (v: T) => void
  etiqueta: string
}) {
  return (
    <select aria-label={etiqueta} className="campo pr-8" value={valor} onChange={(e) => alCambiar(e.target.value as T)}>
      {opciones.map((o) => (
        <option key={o.valor} value={o.valor}>
          {o.texto}
        </option>
      ))}
    </select>
  )
}

export function Segmentado<T extends string>({
  valor,
  opciones,
  alCambiar,
}: {
  valor: T
  opciones: { valor: T; texto: string }[]
  alCambiar: (v: T) => void
}) {
  return (
    <div className="inline-flex rounded-lg border border-slate-300 bg-white p-0.5 shadow-xs">
      {opciones.map((o) => (
        <button
          key={o.valor}
          type="button"
          onClick={() => alCambiar(o.valor)}
          className={`h-8 rounded-md px-3 text-sm font-medium transition ${valor === o.valor ? 'bg-marca text-white' : 'text-slate-700 hover:bg-slate-100'}`}
        >
          {o.texto}
        </button>
      ))}
    </div>
  )
}
