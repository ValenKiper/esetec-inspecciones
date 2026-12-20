import { endOfDay, startOfDay, startOfMonth, subDays } from 'date-fns'
import { aInputFecha, desdeInputFecha } from '../lib/fechas'
import { Segmentado } from './ui'

export type Preset = 'hoy' | 'ayer' | 'semana' | 'mes' | 'rango'

export interface Rango {
  preset: Preset
  inicio: Date
  fin: Date
}

export function rangoDePreset(p: Exclude<Preset, 'rango'>, ahora = new Date()): Rango {
  switch (p) {
    case 'hoy':
      return { preset: p, inicio: startOfDay(ahora), fin: endOfDay(ahora) }
    case 'ayer': {
      const a = subDays(ahora, 1)
      return { preset: p, inicio: startOfDay(a), fin: endOfDay(a) }
    }
    case 'semana':
      return { preset: p, inicio: startOfDay(subDays(ahora, 6)), fin: endOfDay(ahora) }
    case 'mes':
      return { preset: p, inicio: startOfMonth(ahora), fin: endOfDay(ahora) }
  }
}

export function FiltroFechas({ valor, alCambiar }: { valor: Rango; alCambiar: (r: Rango) => void }) {
  return (
    <div className="flex flex-wrap items-center gap-2">
      <Segmentado<Preset>
        valor={valor.preset}
        alCambiar={(p) => alCambiar(p === 'rango' ? { ...valor, preset: 'rango' } : rangoDePreset(p))}
        opciones={[
          { valor: 'hoy', texto: 'Hoy' },
          { valor: 'ayer', texto: 'Ayer' },
          { valor: 'semana', texto: 'Últimos 7 días' },
          { valor: 'mes', texto: 'Este mes' },
          { valor: 'rango', texto: 'Rango' },
        ]}
      />
      {valor.preset === 'rango' && <EntradaRango valor={valor} alCambiar={alCambiar} />}
    </div>
  )
}

export function EntradaRango({
  valor,
  alCambiar,
  etiquetas = ['Desde', 'Hasta'],
}: {
  valor: Rango
  alCambiar: (r: Rango) => void
  etiquetas?: [string, string]
}) {
  return (
    <div className="flex items-center gap-2 text-sm text-slate-600">
      <label className="flex items-center gap-1.5">
        {etiquetas[0]}
        <input
          type="date"
          className="campo"
          value={aInputFecha(valor.inicio)}
          max={aInputFecha(valor.fin)}
          onChange={(e) => {
            const d = desdeInputFecha(e.target.value)
            if (d) alCambiar({ ...valor, inicio: startOfDay(d) })
          }}
        />
      </label>
      <label className="flex items-center gap-1.5">
        {etiquetas[1]}
        <input
          type="date"
          className="campo"
          value={aInputFecha(valor.fin)}
          min={aInputFecha(valor.inicio)}
          onChange={(e) => {
            const d = desdeInputFecha(e.target.value)
            if (d) alCambiar({ ...valor, fin: endOfDay(d) })
          }}
        />
      </label>
    </div>
  )
}
