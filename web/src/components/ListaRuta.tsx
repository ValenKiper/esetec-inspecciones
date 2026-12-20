import { closestCenter, DndContext, KeyboardSensor, PointerSensor, useSensor, useSensors, type DragEndEvent } from '@dnd-kit/core'
import { arrayMove, SortableContext, sortableKeyboardCoordinates, useSortable, verticalListSortingStrategy } from '@dnd-kit/sortable'
import { CSS } from '@dnd-kit/utilities'
import { fmtFecha } from '../lib/fechas'
import type { Trabajo } from '../lib/tipos'
import { InsigniaAusente, InsigniaImportancia, InsigniaUrgencia } from './insignias'

function Fila({ t, n, alQuitar, alSubir, alBajar, seleccionado, alElegir }: {
  t: Trabajo
  n: number
  alQuitar: () => void
  alSubir?: () => void
  alBajar?: () => void
  seleccionado: boolean
  alElegir: () => void
}) {
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } = useSortable({ id: t.id })
  return (
    <li
      ref={setNodeRef}
      style={{ transform: CSS.Transform.toString(transform), transition }}
      className={`flex items-center gap-2 rounded-lg border bg-white px-2 py-2 ${isDragging ? 'z-10 shadow-lg' : ''} ${seleccionado ? 'border-marca ring-2 ring-marca/20' : 'border-slate-200'}`}
      onClick={alElegir}
    >
      <button
        type="button"
        className="cursor-grab touch-none rounded p-1 text-slate-400 hover:bg-slate-100 active:cursor-grabbing"
        aria-label={`Mover PIT ${t.nroPit}`}
        {...attributes}
        {...listeners}
      >
        <svg viewBox="0 0 20 20" className="h-4 w-4" fill="currentColor">
          <path d="M7 4a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0Zm0 6a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0Zm-1.5 7.5a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3ZM16 4a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0Zm-1.5 7.5a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3Zm1.5 4.5a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0Z" />
        </svg>
      </button>
      <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-marca text-sm font-bold text-white">{n}</span>
      <div className="min-w-0 flex-1">
        <div className="truncate text-sm font-medium">{t.direccion}</div>
        <div className="flex flex-wrap items-center gap-1 text-xs text-slate-500">
          PIT {t.nroPit} · vence {fmtFecha(t.vencimiento)} <InsigniaUrgencia t={t} /> <InsigniaImportancia i={t.importancia} /> <InsigniaAusente t={t} />
        </div>
      </div>
      <div className="flex shrink-0 items-center" onClick={(e) => e.stopPropagation()}>
        <button type="button" disabled={!alSubir} onClick={alSubir} className="rounded p-1 text-slate-500 hover:bg-slate-100 disabled:opacity-30" aria-label="Subir">
          ▲
        </button>
        <button type="button" disabled={!alBajar} onClick={alBajar} className="rounded p-1 text-slate-500 hover:bg-slate-100 disabled:opacity-30" aria-label="Bajar">
          ▼
        </button>
        <button type="button" onClick={alQuitar} className="rounded p-1 text-slate-500 hover:bg-red-50 hover:text-vencido" aria-label="Quitar de la ruta">
          ✕
        </button>
      </div>
    </li>
  )
}

export function ListaRuta({
  trabajos,
  alCambiar,
  seleccionado,
  alElegir,
}: {
  trabajos: Trabajo[]
  alCambiar: (ids: string[]) => void
  seleccionado: string | null
  alElegir: (id: string) => void
}) {
  const sensores = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 4 } }),
    useSensor(KeyboardSensor, { coordinateGetter: sortableKeyboardCoordinates }),
  )
  const ids = trabajos.map((t) => t.id)
  function alSoltar(e: DragEndEvent) {
    if (!e.over || e.active.id === e.over.id) return
    alCambiar(arrayMove(ids, ids.indexOf(String(e.active.id)), ids.indexOf(String(e.over.id))))
  }
  return (
    <DndContext sensors={sensores} collisionDetection={closestCenter} onDragEnd={alSoltar}>
      <SortableContext items={ids} strategy={verticalListSortingStrategy}>
        <ol className="flex flex-col gap-1.5">
          {trabajos.map((t, i) => (
            <Fila
              key={t.id}
              t={t}
              n={i + 1}
              seleccionado={seleccionado === t.id}
              alElegir={() => alElegir(t.id)}
              alQuitar={() => alCambiar(ids.filter((x) => x !== t.id))}
              alSubir={i > 0 ? () => alCambiar(arrayMove(ids, i, i - 1)) : undefined}
              alBajar={i < ids.length - 1 ? () => alCambiar(arrayMove(ids, i, i + 1)) : undefined}
            />
          ))}
        </ol>
      </SortableContext>
    </DndContext>
  )
}
