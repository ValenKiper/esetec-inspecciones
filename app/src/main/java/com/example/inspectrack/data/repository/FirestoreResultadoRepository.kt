package com.example.inspectrack.data.repository

import android.util.Log
import com.example.inspectrack.data.firestore.Firestore
import com.example.inspectrack.data.firestore.aMapaFirestore
import com.example.inspectrack.data.firestore.aResultado
import com.example.inspectrack.domain.model.Resultado
import com.example.inspectrack.domain.model.SyncEstado
import com.example.inspectrack.domain.repository.ResultadoRepository
import com.example.inspectrack.domain.repository.TrabajoRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.time.Instant

/**
 * Resultados en la colección "resultados" de Firestore, un documento por trabajo (id = trabajoId).
 * Igual que en [FirestoreTrabajoRepository], las escrituras se encolan sin esperar al servidor.
 *
 * Las fotos pendientes no se suben acá: [programarSubidaFotos] encola un Worker que las sube a
 * Storage cuando haya red (ver SubirFotosWorker).
 */
class FirestoreResultadoRepository(
    private val firestore: FirebaseFirestore,
    private val trabajoRepository: TrabajoRepository,
    private val programarSubidaFotos: (trabajoId: String, nombres: List<String>) -> Unit
) : ResultadoRepository {

    private val coleccion get() = firestore.collection(Firestore.RESULTADOS)

    override fun observarPorPit(nroPit: String): Flow<Resultado?> = flow {
        val trabajo = trabajoRepository.obtenerPorPit(nroPit)
        if (trabajo == null) emit(null) else emitAll(observarPorTrabajo(trabajo.id))
    }

    override fun observarPorTrabajo(trabajoId: String): Flow<Resultado?> = callbackFlow {
        // INCLUDE: avisa también cuando un resultado guardado offline pasa a estar sincronizado.
        val registro = coleccion.document(trabajoId)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    Log.e(Firestore.TAG, "Error escuchando el resultado del trabajo $trabajoId", error)
                    trySend(null)
                    close()
                    return@addSnapshotListener
                }
                trySend(snapshot?.aResultado())
            }
        awaitClose { registro.remove() }
    }.distinctUntilChanged()

    override fun observarEntre(desde: Instant, hasta: Instant): Flow<List<Resultado>> = callbackFlow {
        // Rango sobre un solo campo: no necesita índice compuesto. Solo el supervisor puede leer
        // todos los resultados (las reglas rechazan esta consulta a otros roles).
        val registro = coleccion
            .whereGreaterThanOrEqualTo(Firestore.CAMPO_FECHA, Timestamp(desde))
            .whereLessThan(Firestore.CAMPO_FECHA, Timestamp(hasta))
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(Firestore.TAG, "Error escuchando resultados por fecha", error)
                    val mensaje = if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        "No tenés permiso para ver los trabajos realizados."
                    } else {
                        "No se pudieron cargar los trabajos realizados. Intentá de nuevo."
                    }
                    close(IllegalStateException(mensaje, error))
                    return@addSnapshotListener
                }
                if (snapshot != null) trySend(snapshot.documents.mapNotNull { it.aResultado() })
            }
        awaitClose { registro.remove() }
    }

    override suspend fun registrar(resultado: Resultado) {
        coleccion.document(resultado.trabajoId)
            .set(resultado.aMapaFirestore())
            .addOnFailureListener { e ->
                Log.e(Firestore.TAG, "El servidor rechazó el resultado del trabajo ${resultado.trabajoId}", e)
            }

        val pendientes = resultado.fotos.filterNot { it.subida }.map { it.nombre }
        if (pendientes.isNotEmpty()) programarSubidaFotos(resultado.trabajoId, pendientes)
    }

    /**
     * Consulta solo la caché local: ahí están las escrituras que todavía no confirmó el servidor, y
     * funciona sin conexión. El estado PENDIENTE sale de [aResultado], igual que en la Lista y el Detalle.
     */
    override suspend fun contarSinEnviar(inspectorId: String): Int = try {
        coleccion.whereEqualTo(Firestore.CAMPO_INSPECTOR_ID, inspectorId)
            .get(Source.CACHE)
            .await()
            .documents
            .mapNotNull { it.aResultado() }
            .count { it.sync == SyncEstado.PENDIENTE }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(Firestore.TAG, "No se pudieron contar los resultados sin enviar", e)
        0
    }
}
