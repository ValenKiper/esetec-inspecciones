package com.example.inspectrack.data.repository

import com.example.inspectrack.data.demo.DatosDemo
import com.example.inspectrack.domain.model.Resultado
import com.example.inspectrack.domain.model.SyncEstado
import com.example.inspectrack.domain.repository.ResultadoRepository
import com.example.inspectrack.domain.repository.TrabajoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant

class FakeResultadoRepository(
    private val trabajoRepository: TrabajoRepository? = null
) : ResultadoRepository {

    private val resultadosIniciales = DatosDemo.resultados(ahora = Instant.now(), inspectorId = "insp1", inspectorNombre = "Juan Pérez")

    private val resultadosFlow = MutableStateFlow(resultadosIniciales)

    override fun observarPorPit(nroPit: String): Flow<Resultado?> {
        return resultadosFlow.map { lista ->
            val trabajo = trabajoRepository?.obtenerPorPit(nroPit)
            if (trabajo != null) {
                lista.find { it.trabajoId == trabajo.id }
            } else {
                if (nroPit == "2600034871") lista.find { it.trabajoId == "5" } else null
            }
        }
    }

    override fun observarPorTrabajo(trabajoId: String): Flow<Resultado?> {
        return resultadosFlow.map { lista -> lista.find { it.trabajoId == trabajoId } }
    }

    override suspend fun registrar(resultado: Resultado) {
        resultadosFlow.update { lista ->
            lista.filterNot { it.trabajoId == resultado.trabajoId } + resultado
        }
    }

    override suspend fun contarSinEnviar(inspectorId: String): Int =
        resultadosFlow.value.count { it.inspectorId == inspectorId && it.sync == SyncEstado.PENDIENTE }

    override fun observarEntre(desde: Instant, hasta: Instant): Flow<List<Resultado>> =
        resultadosFlow.map { lista -> lista.filter { !it.fecha.isBefore(desde) && it.fecha.isBefore(hasta) } }
}
