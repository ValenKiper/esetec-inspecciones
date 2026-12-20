package com.example.inspectrack.domain.repository

import com.example.inspectrack.domain.model.AutorRuta
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Trabajo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

/**
 * Los `observar...` emiten la lista en vivo. Si la lectura falla (por ejemplo, el servidor la
 * rechaza), el Flow termina con una excepción cuyo `message` ya está listo para mostrar al usuario:
 * quien lo recolecta tiene que atraparla (`catch`) y ofrecer reintentar.
 */
interface TrabajoRepository {
    fun observarDelInspector(inspectorId: String): Flow<List<Trabajo>>
    fun observarTodos(): Flow<List<Trabajo>>
    suspend fun obtener(id: String): Trabajo?

    /**
     * Un trabajo en vivo: emite de nuevo cada vez que cambia (por ejemplo, al derivarlo a dibujo) y
     * null si no existe. Esta versión por defecto, para los repositorios en memoria, filtra la lista.
     */
    fun observar(id: String): Flow<Trabajo?> =
        observarTodos().map { trabajos -> trabajos.find { it.id == id } }

    suspend fun obtenerPorPit(nroPit: String): Trabajo?
    suspend fun guardar(trabajo: Trabajo)

    /**
     * Borra el trabajo (el supervisor lo anula porque se importó por error o ya no hace falta).
     * No espera al servidor. Los repositorios que no lo necesitan no lo implementan.
     */
    suspend fun eliminar(trabajoId: String) {
        throw UnsupportedOperationException("Este repositorio no permite eliminar trabajos")
    }

    /**
     * Da permiso de solo lectura al [inspectorId] sobre el trabajo con PIT [nroPitOrigen], para que
     * vea el historial de ese PIT aunque lo haya inspeccionado otra persona. Lo llama el supervisor
     * al asignar un trabajo con pitOrigen. Sin reglas de acceso (Fakes) no hace falta: no hace nada.
     */
    suspend fun permitirLecturaHistorial(nroPitOrigen: String, inspectorId: String) {}

    /**
     * Trabajos derivados al dibujante. Firestore lo resuelve con una consulta por dibujanteId (las
     * reglas lo exigen); esta versión por defecto, para los repositorios en memoria, filtra la lista.
     */
    fun observarDelDibujante(dibujanteId: String): Flow<List<Trabajo>> =
        observarTodos().map { trabajos -> trabajos.filter { it.dibujanteId == dibujanteId } }

    /** Pasa el trabajo a EN_DIBUJO con el dibujante elegido. No espera al servidor. */
    suspend fun derivarADibujo(
        trabajoId: String,
        dibujanteId: String,
        dibujanteNombre: String,
        fecha: Instant
    ) {
        val trabajo = obtener(trabajoId) ?: return
        guardar(
            trabajo.copy(
                estado = EstadoTrabajo.EN_DIBUJO,
                dibujanteId = dibujanteId,
                dibujanteNombre = dibujanteNombre,
                fechaDerivacion = fecha
            )
        )
    }

    /**
     * Deshace la derivación: el trabajo vuelve a COMPLETADO y se borran dibujanteId, dibujanteNombre
     * y fechaDerivacion. No espera al servidor.
     */
    suspend fun cancelarDerivacion(trabajoId: String) {
        val trabajo = obtener(trabajoId) ?: return
        guardar(
            trabajo.copy(
                estado = EstadoTrabajo.COMPLETADO,
                dibujanteId = null,
                dibujanteNombre = null,
                fechaDerivacion = null
            )
        )
    }

    /**
     * Entregas de dibujo del dibujante guardadas en este celular que todavía no llegaron al servidor.
     * Solo mira lo local (no necesita conexión). En memoria todo está "enviado": devuelve 0.
     */
    suspend fun contarEntregasSinEnviar(dibujanteId: String): Int = 0

    /** Pasa el trabajo a DIBUJO_ENTREGADO con el link al CAD. No espera al servidor. */
    suspend fun entregarDibujo(
        trabajoId: String,
        cadUrl: String,
        observacion: String?,
        fecha: Instant
    ) {
        val trabajo = obtener(trabajoId) ?: return
        guardar(
            trabajo.copy(
                estado = EstadoTrabajo.DIBUJO_ENTREGADO,
                cadUrl = cadUrl,
                observacionDibujo = observacion,
                fechaEntregaDibujo = fecha
            )
        )
    }
    /**
     * El inspector registró el resultado: el trabajo pasa a COMPLETADO con la [fecha] de la
     * inspección (campo fechaCompletado, que la web usa para filtrar por período). Solo cambia esos
     * dos campos, como piden las reglas para el inspector. No espera al servidor.
     */
    suspend fun marcarCompletado(trabajoId: String, fecha: Instant) {
        val trabajo = obtener(trabajoId) ?: return
        guardar(trabajo.copy(estado = EstadoTrabajo.COMPLETADO, fechaCompletado = fecha))
    }

    /**
     * Cambia el orden de ruta de varios trabajos a la vez (todos o ninguno). [cambios] va de id de
     * trabajo a su número en la ruta; null lo saca de la ruta (y borra quién la armó). Solo cambia
     * ordenRuta, rutaDefinidaPor y rutaActualizada, como piden las reglas para el inspector; si
     * [autor] es el supervisor, además borra clienteAusenteFecha. No espera al servidor.
     */
    suspend fun actualizarOrdenRuta(cambios: Map<String, Int?>, autor: AutorRuta, fecha: Instant) {
        cambios.forEach { (trabajoId, orden) ->
            val trabajo = obtener(trabajoId) ?: return@forEach
            guardar(
                trabajo.copy(
                    ordenRuta = orden,
                    rutaDefinidaPor = if (orden == null) null else autor,
                    rutaActualizada = fecha,
                    // Una ruta nueva del supervisor vuelve a poner como parada a visitar los
                    // trabajos donde el cliente había estado ausente.
                    clienteAusenteFecha = if (autor == AutorRuta.SUPERVISOR) null else trabajo.clienteAusenteFecha
                )
            )
        }
    }

    /**
     * El inspector llegó y el cliente no estaba ([fecha]), o se deshace la marca (null). El trabajo
     * sigue PENDIENTE. Solo cambia clienteAusenteFecha. No espera al servidor.
     */
    suspend fun marcarClienteAusente(trabajoId: String, fecha: Instant?) {
        val trabajo = obtener(trabajoId) ?: return
        guardar(trabajo.copy(clienteAusenteFecha = fecha))
    }
}
