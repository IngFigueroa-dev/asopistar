// Exportación de reportes a Excel (.xlsx) con formato de informe:
// título, fecha de generación, filtros aplicados, encabezados con color,
// filas alternadas, formatos de número / moneda / fecha, fila de totales,
// filtros de Excel, encabezado fijo al desplazarse y ajuste para imprimir.
//
// ExcelJS se carga solo cuando el usuario pide el archivo, para no hacer
// más pesada la carga inicial de la aplicación.

const FUENTE = 'Calibri'
const COLOR_PRINCIPAL = 'FF0D9488'   // verde azulado ASOPISTAR
const COLOR_FILA_PAR = 'FFF0FDFA'
const COLOR_BORDE = 'FFCBD5E1'
const COLOR_TEXTO_SUAVE = 'FF64748B'

const FORMATO_EXCEL = {
  number: '#,##0',
  numberDecimal: '#,##0.0#',
  decimal: '#,##0.000',
  currency: '"$"#,##0',
  date: 'dd/mm/yyyy',
  datetime: 'dd/mm/yyyy hh:mm',
}

const pad2 = n => String(n).padStart(2, '0')

// ExcelJS guarda las fechas en UTC. Se arma la fecha con los componentes
// locales para que en Excel se vea la misma hora que en la pantalla.
const aFechaExcel = (value, format) => {
  if (format === 'date') {
    const [y, m, d] = String(value).slice(0, 10).split('-').map(Number)
    if (!y || !m || !d) return null
    return new Date(Date.UTC(y, m - 1, d))
  }
  const f = new Date(value)
  if (isNaN(f)) return null
  return new Date(Date.UTC(f.getFullYear(), f.getMonth(), f.getDate(), f.getHours(), f.getMinutes()))
}

const valorCelda = (value, format) => {
  if (value === null || value === undefined || value === '') return null
  switch (format) {
    case 'date':
    case 'datetime':
      return aFechaExcel(value, format) ?? String(value)
    case 'number':
    case 'decimal':
    case 'currency': {
      const n = Number(value)
      return isNaN(n) ? String(value) : n
    }
    case 'badge': {
      if (value === 'Y') return 'Sí'
      if (value === 'N') return 'No'
      const t = String(value).replace(/_/g, ' ').toLowerCase()
      return t.charAt(0).toUpperCase() + t.slice(1)
    }
    default:
      return typeof value === 'number' ? value : String(value)
  }
}

// Ancho aproximado de lo que se ve en la celda, para ajustar la columna
const anchoTexto = (v, format) => {
  if (v === null || v === undefined) return 2
  if (v instanceof Date) return format === 'datetime' ? 16 : 10
  if (typeof v === 'number') {
    const base = Math.round(v).toLocaleString('es-CO').length
    return base + (format === 'currency' ? 2 : 3)
  }
  return String(v).length
}

const textoFiltros = (filtrosActivos, filtrosConfig = []) =>
  Object.entries(filtrosActivos || {})
    .filter(([, v]) => v !== '' && v !== null && v !== undefined)
    .map(([k, v]) => {
      const def = filtrosConfig.find(f => f.key === k)
      let valor = String(v)
      if (def?.type === 'date') {
        const [y, m, d] = valor.split('-')
        if (d) valor = `${d}/${m}/${y}`
      } else if (def?.type === 'select') {
        valor = valor.replace(/_/g, ' ')
      }
      return `${def?.label ?? k}: ${valor}`
    })
    .join('   ·   ')

export async function exportarExcel({ datos, config, filtrosActivos }) {
  const { default: ExcelJS } = await import('exceljs')
  const columnas = config.columnas
  const nCols = columnas.length
  const ahora = new Date()

  const libro = new ExcelJS.Workbook()
  libro.creator = 'ASOPISTAR'
  libro.created = ahora

  const hoja = libro.addWorksheet(config.label.slice(0, 31), {
    pageSetup: {
      orientation: nCols > 6 ? 'landscape' : 'portrait',
      paperSize: 1,              // 1 = carta (Letter)
      fitToPage: true, fitToWidth: 1, fitToHeight: 0,
      margins: { left: 0.4, right: 0.4, top: 0.6, bottom: 0.6, header: 0.3, footer: 0.3 },
    },
    headerFooter: {
      oddFooter: `&L&8ASOPISTAR — ${config.label}&R&8Página &P de &N`,
    },
  })

  // ── Encabezado del informe ──
  const tituloFila = hoja.addRow(['ASOPISTAR'])
  hoja.mergeCells(1, 1, 1, nCols)
  tituloFila.height = 26
  tituloFila.getCell(1).font = { name: FUENTE, size: 18, bold: true, color: { argb: COLOR_PRINCIPAL } }

  const subFila = hoja.addRow([`Reporte de ${config.label}`])
  hoja.mergeCells(2, 1, 2, nCols)
  subFila.height = 20
  subFila.getCell(1).font = { name: FUENTE, size: 13, bold: true, color: { argb: 'FF0F172A' } }

  const generado = `Generado el ${pad2(ahora.getDate())}/${pad2(ahora.getMonth() + 1)}/${ahora.getFullYear()} a las ${pad2(ahora.getHours())}:${pad2(ahora.getMinutes())}`
  const metaFila = hoja.addRow([generado])
  hoja.mergeCells(3, 1, 3, nCols)
  metaFila.getCell(1).font = { name: FUENTE, size: 10, italic: true, color: { argb: COLOR_TEXTO_SUAVE } }

  const filtros = textoFiltros(filtrosActivos, config.filtros)
  const filtroFila = hoja.addRow([filtros ? `Filtros: ${filtros}` : 'Filtros: ninguno (todos los registros)'])
  hoja.mergeCells(4, 1, 4, nCols)
  filtroFila.getCell(1).font = { name: FUENTE, size: 10, color: { argb: COLOR_TEXTO_SUAVE } }

  hoja.addRow([])

  // ── Encabezados de la tabla ──
  const filaEncabezado = hoja.rowCount + 1
  const encabezado = hoja.addRow(columnas.map(c => c.label))
  encabezado.height = 22
  encabezado.eachCell((cell, i) => {
    const col = columnas[i - 1]
    const numerica = ['number', 'decimal', 'currency'].includes(col.format)
    cell.font = { name: FUENTE, bold: true, color: { argb: 'FFFFFFFF' }, size: 11 }
    cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: COLOR_PRINCIPAL } }
    cell.alignment = { vertical: 'middle', horizontal: numerica ? 'right' : 'left', wrapText: true, indent: 1 }
    cell.border = { bottom: { style: 'thin', color: { argb: COLOR_PRINCIPAL } } }
  })

  // ── Datos ──
  const anchos = columnas.map(c => c.label.length)
  datos.forEach((row, idx) => {
    const valores = columnas.map(c => valorCelda(row[c.key], c.format))
    const fila = hoja.addRow(valores)
    fila.eachCell({ includeEmpty: true }, (cell, i) => {
      const col = columnas[i - 1]
      if (FORMATO_EXCEL[col.format]) cell.numFmt = FORMATO_EXCEL[col.format]
      if (col.format === 'number' && typeof cell.value === 'number' && !Number.isInteger(cell.value)) {
        cell.numFmt = FORMATO_EXCEL.numberDecimal
      }
      cell.font = { name: FUENTE, size: 10 }
      const numerica = ['number', 'decimal', 'currency'].includes(col.format)
      const fecha = col.format === 'date' || col.format === 'datetime'
      cell.alignment = {
        vertical: 'top',
        horizontal: numerica ? 'right' : (fecha || col.key.startsWith('id') ? 'center' : 'left'),
        wrapText: col.key === 'observaciones',
        indent: 1,
      }
      cell.border = { bottom: { style: 'hair', color: { argb: COLOR_BORDE } } }
      if (idx % 2 === 1) cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: COLOR_FILA_PAR } }
    })
    valores.forEach((v, i) => { anchos[i] = Math.max(anchos[i], anchoTexto(v, columnas[i].format)) })
  })

  // ── Totales ──
  hoja.addRow([])
  const filaTotalesNum = hoja.rowCount + 1
  const totales = hoja.addRow(columnas.map((_, i) => (i === 0 ? `Total registros: ${datos.length}` : null)))
  if (config.totalKey) {
    const iTotal = columnas.findIndex(c => c.key === config.totalKey)
    if (iTotal >= 0) {
      const letra = hoja.getColumn(iTotal + 1).letter
      const desde = filaEncabezado + 1
      const hasta = filaEncabezado + datos.length
      const suma = datos.reduce((acc, r) => acc + (Number(r[config.totalKey]) || 0), 0)
      const celdaTotal = totales.getCell(iTotal + 1)
      celdaTotal.value = { formula: `SUM(${letra}${desde}:${letra}${hasta})`, result: suma }
      celdaTotal.numFmt = (columnas[iTotal].format === 'number' && !Number.isInteger(suma)) ? FORMATO_EXCEL.numberDecimal : (FORMATO_EXCEL[columnas[iTotal].format] || FORMATO_EXCEL.number)
      celdaTotal.alignment = { horizontal: 'right', indent: 1 }
      if (iTotal > 1) {
        const etiqueta = totales.getCell(iTotal)
        etiqueta.value = config.totalLabel || 'Total'
        etiqueta.alignment = { horizontal: 'right' }
      }
      anchos[iTotal] = Math.max(anchos[iTotal], anchoTexto(suma, columnas[iTotal].format))
    }
  }
  totales.eachCell({ includeEmpty: true }, cell => {
    cell.font = { name: FUENTE, bold: true, size: 11 }
    cell.border = { top: { style: 'medium', color: { argb: COLOR_PRINCIPAL } } }
  })
  totales.getCell(1).alignment = { horizontal: 'left' }

  // ── Anchos, filtros, encabezado fijo y área de impresión ──
  columnas.forEach((c, i) => {
    const max = c.key === 'observaciones' ? 45 : 40
    hoja.getColumn(i + 1).width = Math.min(Math.max(anchos[i] + 4, 7), max)
  })
  const ultimaLetra = hoja.getColumn(nCols).letter
  if (datos.length > 0) {
    hoja.autoFilter = { from: { row: filaEncabezado, column: 1 }, to: { row: filaEncabezado + datos.length, column: nCols } }
  }
  hoja.views = [{ state: 'frozen', ySplit: filaEncabezado, showGridLines: false }]
  hoja.pageSetup.printArea = `A1:${ultimaLetra}${filaTotalesNum}`
  hoja.pageSetup.printTitlesRow = `${filaEncabezado}:${filaEncabezado}`

  // ── Descargar ──
  const buffer = await libro.xlsx.writeBuffer()
  const blob = new Blob([buffer], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  const fecha = `${ahora.getFullYear()}-${pad2(ahora.getMonth() + 1)}-${pad2(ahora.getDate())}`
  a.download = `ASOPISTAR_${config.label.replace(/\s+/g, '_')}_${fecha}.xlsx`
  document.body.appendChild(a)
  a.click()
  a.remove()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
