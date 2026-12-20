import type { Realizado, Trabajo, Usuario } from '../src/lib/tipos'

export function trabajo(p: Partial<Trabajo> & { id: string }): Trabajo {
  return {
    nroPit: p.id,
    pitOrigen: null,
    servicio: 'Edenor',
    tipoPedido: 'Inspección',
    direccion: `Calle ${p.id}`,
    entreCalles: null,
    partido: 'CABA',
    cliente: null,
    nroCliente: null,
    telefonos: [],
    representanteTecnico: null,
    vencimiento: new Date('2026-12-20T18:00:00-03:00'),
    estado: 'COMPLETADO',
    inspectorId: 'i1',
    latitud: null,
    longitud: null,
    importancia: 'MEDIA',
    dibujanteNombre: null,
    cadUrl: null,
    ordenRuta: null,
    rutaDefinidaPor: null,
    rutaActualizada: null,
    fechaCompletado: null,
    clienteAusenteFecha: null,
    certificacionDiariaId: null,
    fechaCertificacionDiaria: null,
    certificacionMensualId: null,
    fechaCertificacionMensual: null,
    ...p,
  }
}

export function realizado(id: string, fecha: string, p: Partial<Trabajo> = {}, inspectorId = 'i1', veredicto: 'APROBADO' | 'RECHAZADO' = 'APROBADO'): Realizado {
  return {
    trabajo: trabajo({ id, inspectorId, ...p }),
    resultado: { trabajoId: id, inspectorId, inspectorNombre: null, veredicto, observaciones: 'ok', fecha: new Date(fecha), fotos: [] },
  }
}

export const usuarios = new Map<string, Usuario>([
  ['i1', { id: 'i1', nombre: 'Zoe Pérez', rol: 'INSPECTOR', zona: 'CAPITAL' }],
  ['i2', { id: 'i2', nombre: 'Ana Gómez', rol: 'INSPECTOR', zona: 'PROVINCIA' }],
])
