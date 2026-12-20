// Modelo de datos compartido con la app Android (ver app/.../data/firestore/FirestoreMappers.kt).
// Los nombres de colecciones y campos tienen que coincidir con la app y con firestore.rules.

export type Rol = 'INSPECTOR' | 'SUPERVISOR' | 'DIBUJANTE'
export type Zona = 'CAPITAL' | 'PROVINCIA'
export type EstadoTrabajo = 'PENDIENTE' | 'COMPLETADO' | 'EN_DIBUJO' | 'DIBUJO_ENTREGADO'
export type Veredicto = 'APROBADO' | 'RECHAZADO'
export type Importancia = 'ALTA' | 'MEDIA' | 'BAJA'
export type Urgencia = 'VENCIDO' | 'VENCE_PRONTO' | 'EN_PLAZO'
export type QuienRuta = 'SUPERVISOR' | 'INSPECTOR'
export type TipoCertificacion = 'DIARIA' | 'MENSUAL'

export interface Usuario {
  id: string
  nombre: string
  rol: Rol
  zona: Zona
  email?: string
}

export interface Trabajo {
  id: string
  nroPit: string
  pitOrigen: string | null
  servicio: string
  tipoPedido: string
  direccion: string
  entreCalles: string | null
  partido: string | null
  cliente: string | null
  nroCliente: string | null
  telefonos: string[]
  representanteTecnico: string | null
  vencimiento: Date
  estado: EstadoTrabajo
  inspectorId: string | null
  latitud: number | null
  longitud: number | null
  importancia: Importancia
  // Dibujo
  dibujanteNombre: string | null
  cadUrl: string | null
  // Ruta (compartida con la app)
  ordenRuta: number | null
  rutaDefinidaPor: QuienRuta | null
  rutaActualizada: Date | null
  fechaCompletado: Date | null
  /** El inspector fue y el cliente no estaba: sigue PENDIENTE, hay que volver. Lo escribe la app. */
  clienteAusenteFecha: Date | null
  // Certificación (solo la web)
  certificacionDiariaId: string | null
  fechaCertificacionDiaria: Date | null
  certificacionMensualId: string | null
  fechaCertificacionMensual: Date | null
}

export interface Foto {
  nombre: string
  url: string | null
}

export interface Resultado {
  trabajoId: string
  inspectorId: string
  inspectorNombre: string | null
  veredicto: Veredicto
  observaciones: string
  fecha: Date
  fotos: Foto[]
}

/** Un trabajo ya inspeccionado junto con su resultado: lo que el supervisor ve como "realizado". */
export interface Realizado {
  trabajo: Trabajo
  resultado: Resultado
}

export interface Certificacion {
  id: string
  tipo: TipoCertificacion
  /** Período certificado (inclusive), en fechas locales. */
  desde: Date
  hasta: Date
  trabajoIds: string[]
  cantidad: number
  aprobados: number
  rechazados: number
  creadaPorId: string
  creadaPorNombre: string
  fecha: Date
  anulada: boolean
  anuladaPorNombre: string | null
  fechaAnulacion: Date | null
}

export const ESTADO_TEXTO: Record<EstadoTrabajo, string> = {
  PENDIENTE: 'Pendiente',
  COMPLETADO: 'Inspeccionado',
  EN_DIBUJO: 'En dibujo',
  DIBUJO_ENTREGADO: 'Dibujo entregado',
}

export const IMPORTANCIA_TEXTO: Record<Importancia, string> = {
  ALTA: 'Alta',
  MEDIA: 'Media',
  BAJA: 'Baja',
}

export const ZONA_TEXTO: Record<Zona, string> = {
  CAPITAL: 'Capital',
  PROVINCIA: 'Provincia',
}
