import ExcelJS from 'exceljs'
import { describe, expect, it } from 'vitest'
import { generarXlsx } from '../src/lib/excel'
import { COLUMNAS, filas, nombreArchivo, resumenPorInspector } from '../src/lib/planilla'
import { realizado, usuarios } from './datos'

describe('planilla de certificación', () => {
  const lista = [
    realizado('300', '2026-12-20T15:00:00-03:00', {}, 'i1'),
    realizado('100', '2026-12-20T09:00:00-03:00', {}, 'i1', 'RECHAZADO'),
    realizado('200', '2026-12-20T09:00:00-03:00', {}, 'i2'),
    realizado('400', '2026-12-20T19:30:00-03:00', {}, 'i2'), // después del vencimiento (18:00)
  ]

  it('ordena por fecha y hora de inspección, y a igual hora por inspector', () => {
    const f = filas(lista, usuarios)
    expect(f.map((x) => x[3])).toEqual(['200', '100', '300', '400'])
    expect(f.map((x) => x[0])).toEqual([1, 2, 3, 4])
    expect(f[0]).toHaveLength(COLUMNAS.length)
  })

  it('marca veredicto y plazo', () => {
    const f = filas(lista, usuarios)
    const col = (t: string) => COLUMNAS.findIndex((c) => c.titulo === t)
    expect(f[1][col('Veredicto')]).toBe('Rechazado')
    expect(f[3][col('En plazo')]).toBe('No')
    expect(f[0][col('Inspector')]).toBe('Ana Gómez')
  })

  it('resume por inspector', () => {
    expect(resumenPorInspector(lista, usuarios)).toEqual([
      { inspector: 'Ana Gómez', total: 2, aprobados: 2, rechazados: 0, fueraDePlazo: 1 },
      { inspector: 'Zoe Pérez', total: 2, aprobados: 1, rechazados: 1, fueraDePlazo: 0 },
    ])
  })

  it('nombra el archivo según tipo y período', () => {
    const d = new Date(2026, 11, 20)
    expect(nombreArchivo('DIARIA', d, d)).toBe('InspecTrack_Certificacion_diaria_2026-12-20.xlsx')
    expect(nombreArchivo('MENSUAL', new Date(2026, 10, 26), new Date(2026, 11, 25))).toBe(
      'InspecTrack_Certificacion_cierre_2026-11-26_al_2026-12-25.xlsx',
    )
  })

  it('genera un xlsx válido con detalle y resumen', async () => {
    const buf = await generarXlsx({
      tipo: 'MENSUAL',
      desde: new Date(2026, 10, 26),
      hasta: new Date(2026, 11, 25),
      realizados: lista,
      usuarios,
      generadoPor: 'Supervisor Demo',
      certificacionId: 'abc123',
    })
    const wb = new ExcelJS.Workbook()
    await wb.xlsx.load(buf)
    expect(wb.worksheets.map((w) => w.name)).toEqual(['Trabajos', 'Resumen por inspector'])
    const ws = wb.getWorksheet('Trabajos')!
    expect(String(ws.getCell(1, 1).value)).toContain('Certificación de cierre')
    // Encabezado de la tabla después de las filas de información (5 filas con N° de certificación).
    expect(ws.getCell(8, 1).value).toBe('N°')
    expect(ws.getCell(9, 4).value).toBe('200')
    expect(ws.getCell(12, 4).value).toBe('400')
    const wr = wb.getWorksheet('Resumen por inspector')!
    expect(wr.getCell(4, 1).value).toBe('Total')
    expect(wr.getCell(4, 2).value).toBe(4)
  })
})
