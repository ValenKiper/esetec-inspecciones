package com.example.inspectrack.domain.usecase

import com.example.inspectrack.domain.model.inspeccionCompletada
import com.example.inspectrack.domain.repository.ResultadoRepository
import com.example.inspectrack.domain.repository.TrabajoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.ZoneId

/**
 * Trabajos realizados (inspección registrada) entre dos días, ambos incluidos, en la zona horaria
 * del celular: pantalla "Realizados" del supervisor. Del más reciente al más viejo.
 *
 * Se busca por la fecha del resultado, que tienen todos los trabajos (también los cargados antes
 * de existir fechaCompletado), y se cruza con los trabajos para mostrar sus datos.
 */
class ObtenerRealizadosUseCase(
    private val trabajoRepository: TrabajoRepository,
    private val resultadoRepository: ResultadoRepository,
    private val zona: ZoneId = ZoneId.systemDefault()
) {
    operator fun invoke(desde: LocalDate, hasta: LocalDate): Flow<List<TrabajoCompletado>> {
        val (inicio, fin) = if (desde <= hasta) desde to hasta else hasta to desde
        val desdeInstant = inicio.atStartOfDay(zona).toInstant()
        val hastaInstant = fin.plusDays(1).atStartOfDay(zona).toInstant()
        return combine(
            resultadoRepository.observarEntre(desdeInstant, hastaInstant),
            trabajoRepository.observarTodos()
        ) { resultados, trabajos ->
            val porId = trabajos.associateBy { it.id }
            resultados
                .mapNotNull { resultado ->
                    porId[resultado.trabajoId]
                        ?.takeIf { it.estado.inspeccionCompletada }
                        ?.let { TrabajoCompletado(it, resultado) }
                }
                .sortedByDescending { it.resultado?.fecha }
        }
    }
}
