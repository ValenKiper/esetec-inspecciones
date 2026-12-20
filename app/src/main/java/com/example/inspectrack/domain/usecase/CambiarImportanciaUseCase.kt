package com.example.inspectrack.domain.usecase

import com.example.inspectrack.domain.model.Importancia
import com.example.inspectrack.domain.repository.TrabajoRepository

/** El supervisor cambia la importancia de un trabajo (Alta, Media o Baja). */
class CambiarImportanciaUseCase(
    private val trabajoRepository: TrabajoRepository
) {
    suspend operator fun invoke(trabajoId: String, importancia: Importancia): Result<Unit> {
        val trabajo = trabajoRepository.obtener(trabajoId)
            ?: return Result.failure(IllegalStateException("No se encontró el trabajo."))
        if (trabajo.importancia != importancia) {
            trabajoRepository.guardar(trabajo.copy(importancia = importancia))
        }
        return Result.success(Unit)
    }
}
