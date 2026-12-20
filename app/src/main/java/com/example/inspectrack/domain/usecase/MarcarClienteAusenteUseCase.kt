package com.example.inspectrack.domain.usecase

import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.repository.TrabajoRepository
import java.time.Instant

/**
 * El inspector llegó y el cliente no estaba: el trabajo sigue pendiente (hay que volver), pero en la
 * ruta queda salteado y puede seguir con la siguiente parada. [ausente] = false deshace la marca.
 */
class MarcarClienteAusenteUseCase(
    private val trabajoRepository: TrabajoRepository
) {
    suspend operator fun invoke(
        trabajoId: String,
        ausente: Boolean = true,
        ahora: Instant = Instant.now()
    ): Result<Unit> {
        val trabajo = trabajoRepository.obtener(trabajoId)
            ?: return Result.failure(IllegalStateException("No se encontró el trabajo."))
        if (trabajo.estado != EstadoTrabajo.PENDIENTE) {
            return Result.failure(IllegalStateException("Este trabajo ya no está pendiente."))
        }
        return try {
            trabajoRepository.marcarClienteAusente(trabajoId, if (ausente) ahora else null)
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "No se pudo marcar el cliente ausente.", e))
        }
    }
}
