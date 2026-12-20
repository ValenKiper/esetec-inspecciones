package com.example.inspectrack.data.demo

import android.util.Log
import com.example.inspectrack.data.firestore.Firestore
import com.example.inspectrack.data.firestore.aMapaFirestore
import com.example.inspectrack.data.firestore.camposDibujoFirestore
import com.example.inspectrack.domain.geo.Geocodificador
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.time.Instant

/**
 * Solo para builds debug. Primero sube el volumen de prueba de [DatosVolumen] para todos los
 * inspectores. Después, como antes, sube los mismos trabajos de prueba que usan los Fake,
 * asignados al inspector de demo, con sus resultados. Los trabajos 7 y 8 quedan derivados a
 * dibujante@demo.com (en dibujo y con el dibujo entregado).
 *
 * Los documentos usan ids fijos ("demo-1" … "demo-8"), así que apretar el botón de nuevo
 * los pisa con vencimientos recalculados en vez de duplicarlos.
 */
class CargadorDatosDemo(
    private val firestore: FirebaseFirestore,
    private val geocodificador: Geocodificador
) {

    private class InspectorDemo(val uid: String, val nombre: String)

    /**
     * Carga el volumen de prueba para todos los inspectores y, si encuentra al inspector de demo,
     * también los trabajos de demo fijos (historial, dibujos).
     */
    suspend fun cargar(): Result<String> = try {
        val inspectores = leerInspectores()
        if (inspectores.isEmpty()) {
            Result.failure(IllegalStateException("No hay ningún usuario con rol INSPECTOR en la colección usuarios."))
        } else {
            val volumen = cargarVolumen(inspectores)
            val base = cargarDemoBase(inspectores)
            Result.success(
                volumen + " " + base.fold({ it }, { "Demo fija no cargada: ${it.message}" })
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(Firestore.TAG, "Error cargando datos de demo", e)
        Result.failure(IllegalStateException(mensajeDeError(e)))
    }

    /** Ver [DatosVolumen]. Devuelve el resumen para mostrar. */
    private suspend fun cargarVolumen(inspectores: List<DocumentSnapshot>): String {
        val lote = DatosVolumen.generar(
            inspectores.map { DatosVolumen.InspectorVolumen(it.id, it.getString(Firestore.CAMPO_NOMBRE) ?: it.id) },
            Instant.now()
        )
        val escrituras = lote.trabajos.map { trabajo ->
            // set() sin merge: deja cada trabajo como nuevo (sin ruta ni marcas de pruebas anteriores).
            val datos = trabajo.aMapaFirestore() +
                (Firestore.CAMPO_LECTORES_HISTORIAL to emptyList<String>()) +
                listOfNotNull(trabajo.fechaCompletado?.let { Firestore.CAMPO_FECHA_COMPLETADO to Timestamp(it) })
            firestore.collection(Firestore.TRABAJOS).document(trabajo.id) to datos
        } + lote.resultados.map { resultado ->
            firestore.collection(Firestore.RESULTADOS).document(resultado.trabajoId) to resultado.aMapaFirestore()
        }
        // Firestore admite hasta 500 escrituras por batch.
        escrituras.chunked(MAX_ESCRITURAS_POR_BATCH).forEach { parte ->
            val batch = firestore.batch()
            parte.forEach { (ref, datos) -> batch.set(ref, datos) }
            batch.commit().await()
        }
        val pendientes = lote.trabajos.count { it.estado == EstadoTrabajo.PENDIENTE }
        return "Listo: $pendientes pendientes y ${lote.resultados.size} realizados de prueba " +
            "para ${inspectores.size} inspectores."
    }

    private suspend fun cargarDemoBase(inspectores: List<DocumentSnapshot>): Result<String> = try {
        val inspector = elegirInspectorDemo(inspectores).getOrElse { return Result.failure(it) }
        // La visita anterior del PIT 2600034871 la hizo inspector2 (si existe), para mostrar
        // historial de otro inspector. Si no está cargado, queda el mismo inspector de demo.
        val inspectorHistorial = buscarPorEmail(inspectores, EMAIL_INSPECTOR_HISTORIAL)
            ?.takeIf { it.uid != inspector.uid }
            ?: inspector

        // Los trabajos 7 (en dibujo) y 8 (dibujo entregado) se derivan a dibujante@demo.com. Si no
        // existe, quedan COMPLETADOS y aprobados, listos para derivar desde el Panel.
        val dibujante = buscarDibujanteDemo()

        val ahora = Instant.now()
        val trabajosConCoordenadasFijas = DatosDemo.trabajos(
            ahora, inspector.uid, PREFIJO_ID,
            inspectorHistorialId = inspectorHistorial.uid,
            dibujante = dibujante
        )
        // La ubicación sale de la dirección real. Las coordenadas fijas de DatosDemo quedan solo
        // como respaldo si el geocodificador no encuentra alguna (o no hay servicio).
        var sinGeocodificar = 0
        val trabajos = trabajosConCoordenadasFijas.map { trabajo ->
            val coordenadas = geocodificador.geocodificar(trabajo.direccion, trabajo.partido)
            if (coordenadas != null) {
                trabajo.copy(latitud = coordenadas.latitud, longitud = coordenadas.longitud)
            } else {
                sinGeocodificar++
                trabajo
            }
        }
        val resultados = DatosDemo.resultados(
            ahora, inspector.uid, PREFIJO_ID,
            inspectorHistorialId = inspectorHistorial.uid,
            inspectorHistorialNombre = inspectorHistorial.nombre,
            inspectorNombre = inspector.nombre
        )

        // Igual que al asignar desde Importar: cada trabajo que es PIT de origen de otro lleva el uid
        // del inspector de ese otro trabajo, para que las reglas le dejen leer el historial.
        val lectoresPorPit = trabajos
            .filter { it.pitOrigen != null && it.inspectorId != null }
            .groupBy({ it.pitOrigen!! }, { it.inspectorId!! })

        val batch = firestore.batch()
        trabajos.forEach { trabajo ->
            // set() sin merge: pisa el documento entero, así cada carga deja la demo como nueva.
            val datos = trabajo.aMapaFirestore() +
                (Firestore.CAMPO_LECTORES_HISTORIAL to lectoresPorPit[trabajo.nroPit].orEmpty().distinct()) +
                trabajo.camposDibujoFirestore()
            batch.set(firestore.collection(Firestore.TRABAJOS).document(trabajo.id), datos)
        }
        resultados.forEach { resultado ->
            batch.set(
                firestore.collection(Firestore.RESULTADOS).document(resultado.trabajoId),
                resultado.aMapaFirestore()
            )
        }
        // Los trabajos de demo sin resultado vuelven a Pendiente: se borra el resultado que haya quedado
        // de una prueba anterior, si no el trabajo aparece pendiente y con un resultado a la vez.
        val conResultado = resultados.map { it.trabajoId }.toSet()
        trabajos.filter { it.id !in conResultado }.forEach { trabajo ->
            batch.delete(firestore.collection(Firestore.RESULTADOS).document(trabajo.id))
        }
        batch.commit().await()

        val detalleHistorial = if (inspectorHistorial.uid != inspector.uid) {
            " Historial del PIT ${DatosDemo.PIT_CON_HISTORIAL} a cargo de ${inspectorHistorial.nombre}."
        } else ""
        val detalleDibujo = if (dibujante != null) {
            " Dibujos de demo derivados a ${dibujante.nombre}."
        } else {
            " No se encontró $EMAIL_DIBUJANTE_DEMO: los trabajos 7 y 8 quedan aprobados, sin derivar."
        }
        val detalleUbicacion = if (sinGeocodificar > 0) {
            " $sinGeocodificar dirección(es) no se pudieron ubicar: usan la ubicación de respaldo."
        } else ""
        Result.success(
            "Demo fija: ${trabajos.size} trabajos y ${resultados.size} resultados para ${inspector.nombre}." +
                detalleHistorial + detalleDibujo + detalleUbicacion
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(Firestore.TAG, "Error cargando la demo fija", e)
        Result.failure(IllegalStateException(mensajeDeError(e)))
    }

    /**
     * Busca en "usuarios" el inspector de demo. Los perfiles no tienen email obligatorio, así que
     * primero busca uno con email = inspector@demo.com y, si no hay, usa el único inspector que exista.
     */
    private fun elegirInspectorDemo(inspectores: List<DocumentSnapshot>): Result<InspectorDemo> {
        val elegido = inspectores.firstOrNull {
            it.getString(Firestore.CAMPO_EMAIL).equals(EMAIL_INSPECTOR_DEMO, ignoreCase = true)
        } ?: inspectores.singleOrNull()

        if (elegido == null) {
            val mensaje = if (inspectores.isEmpty()) {
                "No hay ningún usuario con rol INSPECTOR en la colección usuarios."
            } else {
                "Hay ${inspectores.size} inspectores. Agregale el campo email = $EMAIL_INSPECTOR_DEMO " +
                    "al perfil del inspector de demo para saber cuál usar."
            }
            return Result.failure(IllegalStateException(mensaje))
        }
        return Result.success(elegido.aInspectorDemo(EMAIL_INSPECTOR_DEMO))
    }

    // Source.SERVER: sin conexión falla enseguida, en vez de usar una caché vacía o vieja.
    private suspend fun leerInspectores(): List<DocumentSnapshot> =
        firestore.collection(Firestore.USUARIOS)
            .whereEqualTo(Firestore.CAMPO_ROL, "INSPECTOR")
            .get(Source.SERVER)
            .await()
            .documents

    /** Perfil con email = dibujante@demo.com y rol DIBUJANTE, o null si no existe. */
    private suspend fun buscarDibujanteDemo(): DatosDemo.DibujanteDemo? =
        firestore.collection(Firestore.USUARIOS)
            .whereEqualTo(Firestore.CAMPO_ROL, "DIBUJANTE")
            .get(Source.SERVER)
            .await()
            .documents
            .firstOrNull { it.getString(Firestore.CAMPO_EMAIL).equals(EMAIL_DIBUJANTE_DEMO, ignoreCase = true) }
            ?.let { DatosDemo.DibujanteDemo(id = it.id, nombre = it.getString(Firestore.CAMPO_NOMBRE) ?: EMAIL_DIBUJANTE_DEMO) }

    private fun buscarPorEmail(inspectores: List<DocumentSnapshot>, email: String): InspectorDemo? =
        inspectores.firstOrNull { it.getString(Firestore.CAMPO_EMAIL).equals(email, ignoreCase = true) }
            ?.aInspectorDemo(email)

    private fun DocumentSnapshot.aInspectorDemo(emailPorDefecto: String) =
        InspectorDemo(uid = id, nombre = getString(Firestore.CAMPO_NOMBRE) ?: emailPorDefecto)

    private fun mensajeDeError(e: Exception): String = when {
        e is FirebaseNetworkException ||
            (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE) ->
            "Sin conexión: los datos de demo necesitan Internet."
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Permiso denegado. ¿Publicaste las reglas nuevas y tu usuario tiene rol SUPERVISOR?"
        else -> "No se pudieron cargar los datos de demo. Mirá el logcat (${Firestore.TAG})."
    }

    private companion object {
        const val EMAIL_INSPECTOR_DEMO = "inspector@demo.com"
        const val EMAIL_INSPECTOR_HISTORIAL = "inspector2@demo.com"
        const val EMAIL_DIBUJANTE_DEMO = "dibujante@demo.com"
        const val PREFIJO_ID = "demo-"
        const val MAX_ESCRITURAS_POR_BATCH = 450
    }
}
