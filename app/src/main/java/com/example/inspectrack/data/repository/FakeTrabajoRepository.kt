package com.example.inspectrack.data.repository

import com.example.inspectrack.data.demo.DatosDemo
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.repository.TrabajoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant

class FakeTrabajoRepository : TrabajoRepository {

    private val trabajosIniciales = DatosDemo.trabajos(
        ahora = Instant.now(),
        inspectorId = "insp1",
        dibujante = DatosDemo.DibujanteDemo(id = "dib1", nombre = "Carlos Ruiz")
    )

    private val trabajosFlow = MutableStateFlow(trabajosIniciales)

    override fun observarDelInspector(inspectorId: String): Flow<List<Trabajo>> {
        return trabajosFlow.map { lista -> lista.filter { it.inspectorId == inspectorId } }
    }

    override fun observarTodos(): Flow<List<Trabajo>> {
        return trabajosFlow
    }

    override suspend fun obtener(id: String): Trabajo? {
        return trabajosFlow.value.find { it.id == id }
    }

    override suspend fun obtenerPorPit(nroPit: String): Trabajo? {
        return trabajosFlow.value.find { it.nroPit == nroPit }
    }

    override suspend fun eliminar(trabajoId: String) {
        trabajosFlow.update { lista -> lista.filterNot { it.id == trabajoId } }
    }

    override suspend fun guardar(trabajo: Trabajo) {
        trabajosFlow.update { lista ->
            val index = lista.indexOfFirst { it.id == trabajo.id }
            if (index >= 0) {
                lista.toMutableList().apply { set(index, trabajo) }
            } else {
                lista + trabajo
            }
        }
    }
}
