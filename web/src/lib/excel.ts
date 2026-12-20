import { fmtFecha, fmtFechaHora } from './fechas'
import { COLUMNAS, filas, nombreArchivo, resumenPorInspector, titulo } from './planilla'
import type { Realizado, TipoCertificacion, Usuario } from './tipos'

export interface DatosPlanilla {
  tipo: TipoCertificacion | null
  desde: Date
  hasta: Date
  realizados: Realizado[]
  usuarios: Map<string, Usuario>
  generadoPor: string
  /** Id de la certificación (si la hay), para identificar el documento. */
  certificacionId?: string
  fechaCertificacion?: Date
}

const AZUL = 'FF0B3B8F'
const AZUL_CLARO = 'FFD9E2FF'
const GRIS = 'FFF5F6F8'
const ROJO = 'FFC62828'
const VERDE = 'FF2E7D32'

/** Arma el .xlsx. ExcelJS se carga recién acá (es pesado). */
export async function generarXlsx(d: DatosPlanilla): Promise<ArrayBuffer> {
  const { default: ExcelJS } = await import('exceljs')
  const wb = new ExcelJS.Workbook()
  wb.creator = 'InspecTrack'
  wb.created = new Date()

  // ---------- Hoja 1: detalle ----------
  const ws = wb.addWorksheet('Trabajos', {
    pageSetup: { orientation: 'landscape', paperSize: 9, fitToPage: true, fitToWidth: 1, fitToHeight: 0 },
    headerFooter: { oddFooter: '&LInspecTrack&RPágina &P de &N' },
  })
  ws.columns = COLUMNAS.map((c) => ({ width: c.ancho }))
  const ultimaCol = COLUMNAS.length

  ws.mergeCells(1, 1, 1, ultimaCol)
  const t = ws.getCell(1, 1)
  t.value = `ESETEC · ${titulo(d.tipo)}`
  t.font = { bold: true, size: 16, color: { argb: 'FFFFFFFF' } }
  t.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: AZUL } }
  t.alignment = { vertical: 'middle', indent: 1 }
  ws.getRow(1).height = 30

  const aprobados = d.realizados.filter((r) => r.resultado.veredicto === 'APROBADO').length
  const info: [string, string][] = [
    ['Período', d.desde.toDateString() === d.hasta.toDateString() ? fmtFecha(d.desde) : `${fmtFecha(d.desde)} al ${fmtFecha(d.hasta)}`],
    [d.tipo ? 'Certificado por' : 'Generado por', d.generadoPor],
    [d.tipo ? 'Fecha de certificación' : 'Fecha de generación', fmtFechaHora(d.fechaCertificacion ?? new Date())],
    ['Trabajos', `${d.realizados.length}  (aprobados: ${aprobados} · rechazados: ${d.realizados.length - aprobados})`],
  ]
  if (d.certificacionId) info.push(['N° de certificación', d.certificacionId])
  info.forEach(([k, v], i) => {
    const fila = ws.getRow(2 + i)
    fila.getCell(1).value = k
    ws.mergeCells(2 + i, 1, 2 + i, 3)
    fila.getCell(1).font = { bold: true, color: { argb: 'FF44464F' } }
    fila.getCell(4).value = v
    ws.mergeCells(2 + i, 4, 2 + i, 10)
  })

  const filaEncabezado = 2 + info.length + 1
  const enc = ws.getRow(filaEncabezado)
  COLUMNAS.forEach((c, i) => {
    const celda = enc.getCell(i + 1)
    celda.value = c.titulo
    celda.font = { bold: true, color: { argb: 'FF001945' } }
    celda.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: AZUL_CLARO } }
    celda.alignment = { vertical: 'middle', horizontal: 'center', wrapText: true }
    celda.border = { bottom: { style: 'medium', color: { argb: AZUL } } }
  })
  enc.height = 30

  const datos = filas(d.realizados, d.usuarios)
  const iVeredicto = COLUMNAS.findIndex((c) => c.titulo === 'Veredicto')
  const iPlazo = COLUMNAS.findIndex((c) => c.titulo === 'En plazo')
  datos.forEach((valores, n) => {
    const fila = ws.getRow(filaEncabezado + 1 + n)
    valores.forEach((v, i) => {
      const celda = fila.getCell(i + 1)
      celda.value = v
      const col = COLUMNAS[i]
      celda.alignment = { vertical: 'top', horizontal: col.centrado ? 'center' : 'left', wrapText: col.ajustar }
      celda.border = { bottom: { style: 'thin', color: { argb: 'FFE0E2E8' } } }
      if (n % 2 === 1) celda.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: GRIS } }
    })
    const ver = fila.getCell(iVeredicto + 1)
    ver.font = { bold: true, color: { argb: ver.value === 'Aprobado' ? VERDE : ROJO } }
    const plazo = fila.getCell(iPlazo + 1)
    if (plazo.value === 'No') plazo.font = { bold: true, color: { argb: ROJO } }
  })

  ws.views = [{ state: 'frozen', ySplit: filaEncabezado, xSplit: 4 }]
  if (datos.length > 0) {
    ws.autoFilter = { from: { row: filaEncabezado, column: 1 }, to: { row: filaEncabezado + datos.length, column: ultimaCol } }
  }
  ws.pageSetup.printTitlesRow = `${filaEncabezado}:${filaEncabezado}`

  // Firma (solo certificaciones)
  if (d.tipo) {
    const f = filaEncabezado + datos.length + 3
    ws.getCell(f, 2).value = '______________________________'
    ws.getCell(f + 1, 2).value = `Firma y aclaración: ${d.generadoPor}`
    ws.mergeCells(f, 2, f, 6)
    ws.mergeCells(f + 1, 2, f + 1, 6)
  }

  // ---------- Hoja 2: resumen por inspector ----------
  const wr = wb.addWorksheet('Resumen por inspector')
  wr.columns = [{ width: 30 }, { width: 12 }, { width: 12 }, { width: 12 }, { width: 16 }]
  const encR = wr.addRow(['Inspector', 'Trabajos', 'Aprobados', 'Rechazados', 'Fuera de plazo'])
  encR.eachCell((c) => {
    c.font = { bold: true, color: { argb: 'FFFFFFFF' } }
    c.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: AZUL } }
    c.alignment = { horizontal: 'center' }
  })
  const resumen = resumenPorInspector(d.realizados, d.usuarios)
  resumen.forEach((x) => wr.addRow([x.inspector, x.total, x.aprobados, x.rechazados, x.fueraDePlazo]))
  const tot = wr.addRow([
    'Total',
    resumen.reduce((s, x) => s + x.total, 0),
    resumen.reduce((s, x) => s + x.aprobados, 0),
    resumen.reduce((s, x) => s + x.rechazados, 0),
    resumen.reduce((s, x) => s + x.fueraDePlazo, 0),
  ])
  tot.font = { bold: true }
  tot.eachCell((c) => (c.border = { top: { style: 'medium', color: { argb: AZUL } } }))
  wr.eachRow((row, i) => {
    if (i > 1) row.eachCell((c, col) => col > 1 && (c.alignment = { horizontal: 'center' }))
  })
  wr.views = [{ state: 'frozen', ySplit: 1 }]

  return (await wb.xlsx.writeBuffer()) as ArrayBuffer
}

/** Genera el .xlsx en el navegador y lo descarga. */
export async function descargarPlanilla(d: DatosPlanilla): Promise<void> {
  const buffer = await generarXlsx(d)
  const blob = new Blob([buffer], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = nombreArchivo(d.tipo, d.desde, d.hasta)
  document.body.appendChild(a)
  a.click()
  a.remove()
  setTimeout(() => URL.revokeObjectURL(url), 10_000)
}
