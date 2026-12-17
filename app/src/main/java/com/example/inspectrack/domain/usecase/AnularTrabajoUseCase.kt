package com.example.inspectrack.domain.usecase

import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.repository.TrabajoRepository

/**
 * El supervisor anula un trabajo PENDIENTE (se importó por error o ya no hace falta): se borra y
 * deja de aparecerle al inspector. Uno ya inspeccionado no se puede anular, para no perder el resultado.
 */
class AnularTrabajoUseCase(
    private val trabajoRepository: TrabajoRepository
) {
    suspend operator fun invoke(trabajoId: String): Result<Unit> {
        val trabajo = trabajoRepository.obtener(trabajoId)
            ?: return Result.failure(IllegalStateException("No se encontró el trabajo."))
        if (trabajo.estado != EstadoTrabajo.PENDIENTE) {
            return Result.failure(
                IllegalStateException("Solo se pueden anular trabajos pendientes. Este ya fue inspeccionado.")
            )
        }
        trabajoRepository.eliminar(trabajoId)
        return Result.success(Unit)
    }
}
