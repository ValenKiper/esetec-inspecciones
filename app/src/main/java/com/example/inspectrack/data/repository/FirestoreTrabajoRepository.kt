package com.example.inspectrack.data.repository

import android.util.Log
import com.example.inspectrack.data.firestore.Firestore
import com.example.inspectrack.data.firestore.aMapaFirestore
import com.example.inspectrack.data.firestore.aTrabajo
import com.example.inspectrack.data.firestore.camposCompletadoFirestore
import com.example.inspectrack.data.firestore.camposDerivacionFirestore
import com.example.inspectrack.data.firestore.camposEntregaFirestore
import com.example.inspectrack.data.firestore.camposRutaFirestore
import com.example.inspectrack.domain.model.AutorRuta
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Rol
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.repository.AuthRepository
import com.example.inspectrack.domain.repository.TrabajoRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant

/**
 * Trabajos en la colección "trabajos" de Firestore.
 *
 * - Las lecturas en vivo usan snapshot listeners: con la caché persistente, sin conexión devuelven
 *   lo último sincronizado y se actualizan solas al volver la conexión.
 * - Las escrituras NO esperan al servidor: Firestore las aplica en la caché local al instante y las
 *   encola hasta que haya conexión. Si se esperara el `await()`, la app quedaría colgada offline.
 */
class FirestoreTrabajoRepository(
    private val firestore: FirebaseFirestore,
    private val authRepository: AuthRepository
) : TrabajoRepository {

    private val coleccion get() = firestore.collection(Firestore.TRABAJOS)

    override fun observarDelInspector(inspectorId: String): Flow<List<Trabajo>> =
        // El filtro por inspectorId es obligatorio: las reglas rechazan la consulta si un inspector no lo pone.
        observarConsulta(coleccion.whereEqualTo(Firestore.CAMPO_INSPECTOR_ID, inspectorId))

    override fun observarTodos(): Flow<List<Trabajo>> = observarConsulta(coleccion)

    override fun observarDelDibujante(dibujanteId: String): Flow<List<Trabajo>> =
        // Igual que con el inspector: las reglas solo aceptan la consulta filtrada por dibujanteId.
        observarConsulta(coleccion.whereEqualTo(Firestore.CAMPO_DIBUJANTE_ID, dibujanteId))

    override suspend fun derivarADibujo(
        trabajoId: String,
        dibujanteId: String,
        dibujanteNombre: String,
        fecha: Instant
    ) {
        // update() de solo esos campos y sin await(): funciona sin conexión (queda encolado).
        coleccion.document(trabajoId)
            .update(camposDerivacionFirestore(dibujanteId, dibujanteNombre, fecha))
            .addOnFailureListener { e ->
                Log.e(Firestore.TAG, "El servidor rechazó derivar a dibujo el trabajo $trabajoId", e)
            }
    }

    override suspend fun cancelarDerivacion(trabajoId: String) {
        // Vuelve a COMPLETADO y borra los campos del dibujante (no quedan en null: desaparecen),
        // sin esperar al servidor. Al dibujante el trabajo le deja de aparecer en su lista.
        coleccion.document(trabajoId)
            .update(
                mapOf(
                    Firestore.CAMPO_ESTADO to EstadoTrabajo.COMPLETADO.name,
                    Firestore.CAMPO_DIBUJANTE_ID to FieldValue.delete(),
                    Firestore.CAMPO_DIBUJANTE_NOMBRE to FieldValue.delete(),
                    Firestore.CAMPO_FECHA_DERIVACION to FieldValue.delete()
                )
            )
            .addOnFailureListener { e ->
                Log.e(Firestore.TAG, "El servidor rechazó cancelar la derivación del trabajo $trabajoId", e)
            }
    }

    /**
     * Consulta solo la caché local: ahí están las entregas que el servidor todavía no confirmó
     * (hasPendingWrites), y funciona sin conexión. Igual que contarSinEnviar de los resultados.
     */
    override suspend fun contarEntregasSinEnviar(dibujanteId: String): Int = try {
        coleccion.whereEqualTo(Firestore.CAMPO_DIBUJANTE_ID, dibujanteId)
            .get(Source.CACHE)
            .await()
            .documents
            .count { doc ->
                doc.metadata.hasPendingWrites() &&
                    doc.getString(Firestore.CAMPO_ESTADO) == EstadoTrabajo.DIBUJO_ENTREGADO.name
            }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(Firestore.TAG, "No se pudieron contar las entregas sin enviar", e)
        0
    }

    override suspend fun entregarDibujo(
        trabajoId: String,
        cadUrl: String,
        observacion: String?,
        fecha: Instant
    ) {
        // Solo los campos que las reglas le permiten cambiar al dibujante, sin esperar al servidor.
        coleccion.document(trabajoId)
            .update(camposEntregaFirestore(cadUrl, observacion, fecha))
            .addOnFailureListener { e ->
                Log.e(Firestore.TAG, "El servidor rechazó la entrega del dibujo del trabajo $trabajoId", e)
            }
    }

    override suspend fun marcarCompletado(trabajoId: String, fecha: Instant) {
        // Solo estado y fechaCompletado: es lo único que las reglas le dejan cambiar al inspector.
        coleccion.document(trabajoId)
            .update(camposCompletadoFirestore(fecha))
            .addOnFailureListener { e ->
                Log.e(Firestore.TAG, "El servidor rechazó completar el trabajo $trabajoId", e)
            }
    }

    override suspend fun actualizarOrdenRuta(cambios: Map<String, Int?>, autor: AutorRuta, fecha: Instant) {
        if (cambios.isEmpty()) return
        // Un batch: la ruta se guarda entera o no se guarda (nunca a medias). Sin await(): funciona
        // sin conexión y se envía al volver. Firestore admite hasta 500 escrituras por batch, muy
        // por encima de los trabajos pendientes de un inspector.
        val batch = firestore.batch()
        cambios.forEach { (trabajoId, orden) ->
            batch.update(coleccion.document(trabajoId), camposRutaFirestore(orden, autor, fecha))
        }
        batch.commit().addOnFailureListener { e ->
            Log.e(Firestore.TAG, "El servidor rechazó guardar la ruta (${cambios.size} trabajos)", e)
        }
    }

    override suspend fun marcarClienteAusente(trabajoId: String, fecha: Instant?) {
        val tarea = coleccion.document(trabajoId)
            .update(Firestore.CAMPO_CLIENTE_AUSENTE_FECHA, fecha?.let { Timestamp(it) })
        // Con conexión, el servidor contesta en menos de un segundo: se espera un poco para poder
        // avisar si rechaza la marca (si no, la caché la deshace sin que el inspector se entere y
        // la siguiente parada sigue bloqueada). Sin conexión no contesta: queda encolada y se sigue.
        try {
            withTimeoutOrNull(ESPERA_CONFIRMACION_MS) { tarea.await() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            Log.e(Firestore.TAG, "El servidor rechazó marcar cliente ausente en el trabajo $trabajoId", e)
            throw IllegalStateException(
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    "El servidor no aceptó la marca de cliente ausente. Avisale a tu supervisor."
                } else {
                    "No se pudo marcar el cliente ausente. Intentá de nuevo."
                },
                e
            )
        }
    }

    override suspend fun obtener(id: String): Trabajo? = try {
        coleccion.document(id).get().await().aTrabajo()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(Firestore.TAG, "No se pudo leer el trabajo $id", e)
        null
    }

    override fun observar(id: String): Flow<Trabajo?> = callbackFlow {
        // Sin conexión y sin el documento en la caché, Firestore emite un snapshot que no existe: null.
        val registro = coleccion.document(id).addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(Firestore.TAG, "Error escuchando el trabajo $id", error)
                close(IllegalStateException(mensajeErrorLectura(error), error))
                return@addSnapshotListener
            }
            trySend(snapshot?.aTrabajo())
        }
        awaitClose { registro.remove() }
    }

    override suspend fun obtenerPorPit(nroPit: String): Trabajo? = try {
        val usuario = authRepository.usuarioActual.first()
        if (usuario?.rol == Rol.INSPECTOR) {
            // Las reglas solo dejan leer al inspector sus trabajos o los PIT de origen de los suyos,
            // y rechazan una consulta que no filtre por eso. Primero los de origen (que pueden ser
            // de otro inspector) y, si no, uno propio con ese PIT.
            coleccion.whereArrayContains(Firestore.CAMPO_LECTORES_HISTORIAL, usuario.id)
                .get()
                .await()
                .documents
                .firstOrNull { it.getString(Firestore.CAMPO_NRO_PIT) == nroPit }
                ?.aTrabajo()
                ?: primeroDe(
                    coleccion.whereEqualTo(Firestore.CAMPO_NRO_PIT, nroPit)
                        .whereEqualTo(Firestore.CAMPO_INSPECTOR_ID, usuario.id)
                )
        } else {
            primeroDe(coleccion.whereEqualTo(Firestore.CAMPO_NRO_PIT, nroPit))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(Firestore.TAG, "No se pudo buscar el trabajo con PIT $nroPit", e)
        null
    }

    override suspend fun permitirLecturaHistorial(nroPitOrigen: String, inspectorId: String) {
        try {
            // Lo hace el supervisor, que puede consultar todos los trabajos.
            val documentos = coleccion.whereEqualTo(Firestore.CAMPO_NRO_PIT, nroPitOrigen)
                .get()
                .await()
                .documents
            documentos.forEach { doc ->
                doc.reference
                    .update(Firestore.CAMPO_LECTORES_HISTORIAL, FieldValue.arrayUnion(inspectorId))
                    .addOnFailureListener { e ->
                        Log.e(Firestore.TAG, "No se pudo habilitar el historial del PIT $nroPitOrigen", e)
                    }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(Firestore.TAG, "No se pudo buscar el PIT de origen $nroPitOrigen", e)
        }
    }

    private suspend fun primeroDe(consulta: Query): Trabajo? =
        consulta.limit(1).get().await().documents.firstOrNull()?.aTrabajo()

    override suspend fun guardar(trabajo: Trabajo) {
        // merge: no borra campos que no están en el modelo (lectoresHistorial). Además, cuando el
        // inspector completa un trabajo, el único campo que cambia es "estado", como piden las reglas.
        coleccion.document(trabajo.id)
            .set(trabajo.aMapaFirestore(), SetOptions.merge())
            .addOnFailureListener { e ->
                // Llega acá si el servidor rechaza la escritura (por ejemplo, por las reglas).
                Log.e(Firestore.TAG, "El servidor rechazó guardar el trabajo ${trabajo.id}", e)
            }
    }

    override suspend fun eliminar(trabajoId: String) {
        // Sin await(): funciona sin conexión (queda encolado). Las reglas solo se lo permiten al supervisor.
        coleccion.document(trabajoId)
            .delete()
            .addOnFailureListener { e ->
                Log.e(Firestore.TAG, "El servidor rechazó eliminar el trabajo $trabajoId", e)
            }
    }

    private fun observarConsulta(consulta: Query): Flow<List<Trabajo>> = callbackFlow {
        val registro = consulta.addSnapshotListener { snapshot, error ->
            if (error != null) {
                // Un listener con error ya no recibe más datos. Se cierra el Flow con una excepción con
                // un mensaje para el usuario: la pantalla muestra el error con "Reintentar" (y no una
                // lista vacía, que haría creer que no hay trabajos).
                Log.e(Firestore.TAG, "Error escuchando trabajos", error)
                close(IllegalStateException(mensajeErrorLectura(error), error))
                return@addSnapshotListener
            }
            if (snapshot != null) {
                trySend(snapshot.documents.mapNotNull { it.aTrabajo() })
            }
        }
        awaitClose { registro.remove() }
    }

    private companion object {
        const val ESPERA_CONFIRMACION_MS = 4_000L
    }

    private fun mensajeErrorLectura(error: FirebaseFirestoreException): String = when (error.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "No tenés permiso para ver estos trabajos. Pedile a un administrador que revise tu usuario."
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
            "No se pudo conectar con el servidor. Revisá tu conexión e intentá de nuevo."
        else -> "No se pudieron cargar los trabajos. Intentá de nuevo."
    }
}
