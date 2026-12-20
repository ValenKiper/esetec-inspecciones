package com.example.inspectrack.domain.usecase

import com.example.inspectrack.domain.model.AutorRuta
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Rol
import com.example.inspectrack.domain.model.Usuario
import com.example.inspectrack.domain.repository.TrabajoRepository
import java.time.Instant

/**
 * El supervisor pasa un trabajo PENDIENTE a otro inspector (por ejemplo, porque el asignado faltó).
 * Usa la misma asignación que la importación: si es una reinspección, el nuevo inspector también
 * puede ver la inspección anterior del PIT de origen. El trabajo sale de la ruta del inspector anterior.
 */
class ReasignarTrabajoUseCase(
    private val trabajoRepository: TrabajoRepository,
    private val asignarTrabajoUseCase: AsignarTrabajoUseCase = AsignarTrabajoUseCase(trabajoRepository)
) {
    suspend operator fun invoke(trabajoId: String, inspector: Usuario): Result<Unit> {
        if (inspector.rol != Rol.INSPECTOR) {
            return Result.failure(IllegalArgumentException("${inspector.nombre} no es inspector."))
        }
        val trabajo = trabajoRepository.obtener(trabajoId)
            ?: return Result.failure(IllegalStateException("No se encontró el trabajo."))
        if (trabajo.estado != EstadoTrabajo.PENDIENTE) {
            return Result.failure(IllegalStateException("Solo se pueden reasignar trabajos pendientes."))
        }
        if (trabajo.inspectorId == inspector.id) {
            return Result.failure(IllegalStateException("El trabajo ya está asignado a ${inspector.nombre}."))
        }
        asignarTrabajoUseCase(trabajo, inspector.id)
        // El trabajo sale de la ruta del inspector anterior; el nuevo lo ubica en la suya si quiere.
        if (trabajo.ordenRuta != null || trabajo.rutaDefinidaPor != null || trabajo.clienteAusenteFecha != null) {
            trabajoRepository.actualizarOrdenRuta(mapOf(trabajo.id to null), AutorRuta.SUPERVISOR, Instant.now())
        }
        return Result.success(Unit)
    }
}
