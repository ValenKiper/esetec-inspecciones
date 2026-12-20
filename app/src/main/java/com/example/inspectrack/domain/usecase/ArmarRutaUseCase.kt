package com.example.inspectrack.domain.usecase

import com.example.inspectrack.domain.model.AutorRuta
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.rutaArmadaPorSupervisor
import com.example.inspectrack.domain.repository.TrabajoRepository
import kotlinx.coroutines.flow.first
import java.time.Instant

/**
 * Guarda la ruta de un inspector: el orden en que va a visitar sus trabajos pendientes. La puede
 * armar el propio inspector o, si quiere, su supervisor (no es obligatorio).
 *
 * [ordenIds] son los ids de los trabajos en orden de visita: el primero es el 1. Los pendientes del
 * inspector que no estén en la lista quedan fuera de la ruta. Una lista vacía borra la ruta.
 *
 * Si la armó el supervisor, el inspector la ve pero no la puede cambiar (las reglas de Firestore
 * también lo impiden); el supervisor siempre puede rehacerla o borrarla.
 */
class ArmarRutaUseCase(
    private val trabajoRepository: TrabajoRepository
) {
    suspend operator fun invoke(
        inspectorId: String,
        ordenIds: List<String>,
        autor: AutorRuta,
        ahora: Instant = Instant.now()
    ): Result<Unit> {
        if (ordenIds.toSet().size != ordenIds.size) {
            return Result.failure(IllegalArgumentException("Hay trabajos repetidos en la ruta."))
        }
        val pendientes = try {
            trabajoRepository.observarDelInspector(inspectorId).first()
                .filter { it.inspectorId == inspectorId && it.estado == EstadoTrabajo.PENDIENTE }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.failure(IllegalStateException(e.message ?: "No se pudieron leer los trabajos."))
        }

        if (autor == AutorRuta.INSPECTOR && pendientes.rutaArmadaPorSupervisor()) {
            return Result.failure(
                IllegalStateException("Tu supervisor ya armó tu ruta. Pedile que la cambie si necesitás otro orden.")
            )
        }
        val idsPendientes = pendientes.map { it.id }.toSet()
        if (ordenIds.any { it !in idsPendientes }) {
            return Result.failure(
                IllegalStateException("Algún trabajo de la ruta ya no está pendiente. Revisá la ruta y guardala de nuevo.")
            )
        }

        val posicion = ordenIds.withIndex().associate { (i, id) -> id to i + 1 }
        // Solo se escriben los trabajos que entran, cambian de lugar o salen de la ruta.
        val cambios = pendientes
            .filter { trabajo ->
                val nuevo = posicion[trabajo.id]
                nuevo != trabajo.ordenRuta ||
                    (nuevo != null && trabajo.rutaDefinidaPor != autor) ||
                    // Una ruta nueva del supervisor vuelve a poner como parada a los de cliente ausente.
                    (nuevo != null && autor == AutorRuta.SUPERVISOR && trabajo.clienteAusenteFecha != null)
            }
            .associate { it.id to posicion[it.id] }
        if (cambios.isNotEmpty()) {
            trabajoRepository.actualizarOrdenRuta(cambios, autor, ahora)
        }
        return Result.success(Unit)
    }
}
