package com.example.inspectrack.domain.usecase

import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.ordenadosPorRuta
import com.example.inspectrack.domain.repository.TrabajoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Trabajos pendientes del inspector: primero los de su ruta (si armó una, o se la armó el
 * supervisor), en ese orden, y después el resto por vencimiento.
 */
class ObtenerTrabajosPriorizadosUseCase(
    private val trabajoRepository: TrabajoRepository
) {
    operator fun invoke(inspectorId: String): Flow<List<Trabajo>> {
        return trabajoRepository.observarDelInspector(inspectorId).map { trabajos ->
            trabajos
                .filter { it.estado == EstadoTrabajo.PENDIENTE }
                .ordenadosPorRuta()
        }
    }
}
