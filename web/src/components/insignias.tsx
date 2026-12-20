import { fmtFechaHora, urgencia } from '../lib/fechas'
import type { Importancia, Trabajo, Veredicto } from '../lib/tipos'
import { ESTADO_TEXTO, IMPORTANCIA_TEXTO } from '../lib/tipos'
import { Insignia } from './ui'

export function InsigniaVeredicto({ v }: { v: Veredicto }) {
  return v === 'APROBADO' ? <Insignia tono="verde">Aprobado</Insignia> : <Insignia tono="rojo">Rechazado</Insignia>
}

export function InsigniaUrgencia({ t }: { t: Trabajo }) {
  const u = urgencia(t)
  if (u === 'VENCIDO') return <Insignia tono="rojo">Vencido</Insignia>
  if (u === 'VENCE_PRONTO') return <Insignia tono="ambar">Vence pronto</Insignia>
  return <Insignia tono="verde">En plazo</Insignia>
}

export function InsigniaImportancia({ i }: { i: Importancia }) {
  const tono = i === 'ALTA' ? 'rojo' : i === 'MEDIA' ? 'ambar' : 'gris'
  return <Insignia tono={tono}>{IMPORTANCIA_TEXTO[i]}</Insignia>
}

export function InsigniaEstado({ t }: { t: Trabajo }) {
  const tono = t.estado === 'PENDIENTE' ? 'gris' : t.estado === 'COMPLETADO' ? 'azul' : 'violeta'
  return <Insignia tono={tono}>{ESTADO_TEXTO[t.estado]}</Insignia>
}

export function InsigniaAusente({ t }: { t: Trabajo }) {
  if (!t.clienteAusenteFecha) return null
  return (
    <Insignia tono="ambar" title="El inspector fue y el cliente no estaba. Hay que volver.">
      Cliente ausente {fmtFechaHora(t.clienteAusenteFecha)}
    </Insignia>
  )
}

export function InsigniasCertificacion({ t }: { t: Trabajo }) {
  return (
    <>
      {t.certificacionDiariaId && (
        <Insignia tono="azul" title={`Certificado el ${fmtFechaHora(t.fechaCertificacionDiaria)}`}>
          ✓ Diaria
        </Insignia>
      )}
      {t.certificacionMensualId && (
        <Insignia tono="violeta" title={`Certificado el ${fmtFechaHora(t.fechaCertificacionMensual)}`}>
          ✓ Cierre
        </Insignia>
      )}
    </>
  )
}
