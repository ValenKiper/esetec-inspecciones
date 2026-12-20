import { addDays, endOfDay, format, isValid, parse, startOfDay } from 'date-fns'
import { es } from 'date-fns/locale'
import type { Trabajo, Urgencia } from './tipos'

/** Fechas de los <input type="date">: "yyyy-MM-dd" en hora local. */
export function aInputFecha(d: Date): string {
  return format(d, 'yyyy-MM-dd')
}

export function desdeInputFecha(s: string): Date | null {
  if (!s) return null
  const d = parse(s, 'yyyy-MM-dd', new Date())
  return isValid(d) ? d : null
}

/** Rango [inicio del primer día, fin del último día], inclusive, en hora local. */
export function rangoDias(desde: Date, hasta: Date): { inicio: Date; fin: Date } {
  return { inicio: startOfDay(desde), fin: endOfDay(hasta) }
}

export function hoy(): { inicio: Date; fin: Date } {
  const ahora = new Date()
  return rangoDias(ahora, ahora)
}

/**
 * Período de cierre mensual sugerido: desde el día siguiente al cierre anterior hasta la fecha de
 * cierre. ESETEC cierra a fin de mes (entre el 23 y el 28) y la fecha cambia, así que es editable.
 */
export function periodoCierreSugerido(ultimoCierre: Date | null, ahora = new Date()): { desde: Date; hasta: Date } {
  const desde = ultimoCierre ? addDays(startOfDay(ultimoCierre), 1) : new Date(ahora.getFullYear(), ahora.getMonth() - 1, ahora.getDate() + 1)
  return { desde, hasta: endOfDay(ahora) }
}

export function fmtFecha(d: Date | null | undefined): string {
  return d ? format(d, 'dd/MM/yyyy') : '—'
}

export function fmtFechaHora(d: Date | null | undefined): string {
  return d ? format(d, 'dd/MM/yyyy HH:mm') : '—'
}

export function fmtHora(d: Date | null | undefined): string {
  return d ? format(d, 'HH:mm') : '—'
}

export function fmtFechaLarga(d: Date): string {
  return format(d, "EEEE d 'de' MMMM yyyy", { locale: es })
}

/** Igual que Trabajo.urgencia() de la app: vencido, vence en menos de 48 h, o en plazo. */
export function urgencia(t: Pick<Trabajo, 'vencimiento'>, ahora = new Date()): Urgencia {
  const v = t.vencimiento.getTime()
  if (v < ahora.getTime()) return 'VENCIDO'
  if (v < ahora.getTime() + 48 * 3600 * 1000) return 'VENCE_PRONTO'
  return 'EN_PLAZO'
}

/** ¿La inspección se hizo antes del vencimiento? */
export function enPlazo(vencimiento: Date, fechaInspeccion: Date): boolean {
  return fechaInspeccion.getTime() <= vencimiento.getTime()
}
