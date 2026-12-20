import { describe, expect, it } from 'vitest'
import { enPlazo, periodoCierreSugerido, urgencia } from '../src/lib/fechas'
import { FILTROS_PENDIENTES_VACIOS, FILTROS_VACIOS, filtrarPendientes, filtrarRealizados, ordenarPendientes } from '../src/lib/filtros'
import { sugerirOrdenPorCercania } from '../src/lib/ruta'
import { realizado, trabajo, usuarios } from './datos'

describe('filtros de realizados', () => {
  const lista = [
    realizado('1', '2026-12-20T10:00:00-03:00', { direccion: 'Av. Córdoba 1234' }, 'i1'),
    realizado('2', '2026-12-20T11:00:00-03:00', { certificacionDiariaId: 'c1' }, 'i2', 'RECHAZADO'),
  ]
  it('busca sin acentos ni mayúsculas, también por inspector', () => {
    expect(filtrarRealizados(lista, { ...FILTROS_VACIOS, texto: 'cordoba' }, usuarios).map((r) => r.trabajo.id)).toEqual(['1'])
    expect(filtrarRealizados(lista, { ...FILTROS_VACIOS, texto: 'ana gomez' }, usuarios).map((r) => r.trabajo.id)).toEqual(['2'])
  })
  it('filtra por certificación, veredicto e inspector', () => {
    expect(filtrarRealizados(lista, { ...FILTROS_VACIOS, cert: 'sinDiaria' }, usuarios)).toHaveLength(1)
    expect(filtrarRealizados(lista, { ...FILTROS_VACIOS, veredicto: 'RECHAZADO' }, usuarios)[0].trabajo.id).toBe('2')
    expect(filtrarRealizados(lista, { ...FILTROS_VACIOS, inspectorId: 'i1' }, usuarios)[0].trabajo.id).toBe('1')
  })
})

describe('pendientes', () => {
  const ahora = new Date('2026-12-20T12:00:00-03:00')
  const a = trabajo({ id: 'a', estado: 'PENDIENTE', vencimiento: new Date('2026-12-19T12:00:00-03:00'), importancia: 'BAJA' })
  const b = trabajo({ id: 'b', estado: 'PENDIENTE', vencimiento: new Date('2026-12-21T12:00:00-03:00'), ordenRuta: 2 })
  const c = trabajo({ id: 'c', estado: 'PENDIENTE', vencimiento: new Date('2026-12-30T12:00:00-03:00'), ordenRuta: 1, clienteAusenteFecha: ahora })
  it('calcula urgencia igual que la app (48 h)', () => {
    expect([a, b, c].map((t) => urgencia(t, ahora))).toEqual(['VENCIDO', 'VENCE_PRONTO', 'EN_PLAZO'])
  })
  it('ordena primero por ruta y después por vencimiento', () => {
    expect(ordenarPendientes([a, b, c]).map((t) => t.id)).toEqual(['c', 'b', 'a'])
  })
  it('filtra por importancia, vencimiento y cliente ausente', () => {
    expect(filtrarPendientes([a, b, c], { ...FILTROS_PENDIENTES_VACIOS, importancia: 'BAJA' }, ahora).map((t) => t.id)).toEqual(['a'])
    expect(filtrarPendientes([a, b, c], { ...FILTROS_PENDIENTES_VACIOS, urgencia: 'VENCE_PRONTO' }, ahora).map((t) => t.id)).toEqual(['b'])
    expect(filtrarPendientes([a, b, c], { ...FILTROS_PENDIENTES_VACIOS, soloAusentes: true }, ahora).map((t) => t.id)).toEqual(['c'])
  })
})

describe('fechas y ruta', () => {
  it('en plazo si se inspeccionó hasta el vencimiento inclusive', () => {
    const v = new Date('2026-12-20T18:00:00-03:00')
    expect(enPlazo(v, v)).toBe(true)
    expect(enPlazo(v, new Date(v.getTime() + 1))).toBe(false)
  })
  it('sugiere el cierre desde el día siguiente al último', () => {
    const p = periodoCierreSugerido(new Date(2026, 10, 25, 23, 59), new Date(2026, 11, 24, 10))
    expect(p.desde).toEqual(new Date(2026, 10, 26))
  })
  it('ordena por vecino más cercano manteniendo la primera parada', () => {
    const p = (id: string, lat: number) => trabajo({ id, latitud: lat, longitud: -58.4 })
    const r = sugerirOrdenPorCercania([p('inicio', -34.6), p('lejos', -34.9), p('cerca', -34.61), p('medio', -34.7), trabajo({ id: 'sin' })])
    expect(r.map((t) => t.id)).toEqual(['inicio', 'cerca', 'medio', 'lejos', 'sin'])
  })
})
