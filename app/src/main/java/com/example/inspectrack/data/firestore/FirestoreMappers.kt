package com.example.inspectrack.data.firestore

import android.util.Log
import com.example.inspectrack.domain.model.AutorRuta
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Foto
import com.example.inspectrack.domain.model.Importancia
import com.example.inspectrack.domain.model.Resultado
import com.example.inspectrack.domain.model.SyncEstado
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Veredicto
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot

/** Nombres de colecciones y campos en Firestore, en un solo lugar (deben coincidir con firestore.rules). */
internal object Firestore {
    const val TAG = "InspecTrackFirestore"

    const val TRABAJOS = "trabajos"
    const val RESULTADOS = "resultados"
    const val USUARIOS = "usuarios"

    const val CAMPO_INSPECTOR_ID = "inspectorId"
    const val CAMPO_NRO_PIT = "nroPit"
    const val CAMPO_ROL = "rol"
    const val CAMPO_EMAIL = "email"
    const val CAMPO_NOMBRE = "nombre"
    const val CAMPO_FOTOS = "fotos"

    /**
     * En un trabajo: uids de inspectores que pueden leerlo (solo lectura) porque es el PIT de origen
     * de un trabajo suyo. Lo escribe el supervisor al asignar; lo usan las reglas de lectura.
     */
    const val CAMPO_LECTORES_HISTORIAL = "lectoresHistorial"

    // Dibujo: los escriben solo la derivación (supervisor) y la entrega (dibujante), con update()
    // de esos campos. Tienen que coincidir con firestore.rules.
    const val CAMPO_ESTADO = "estado"
    const val CAMPO_ZONA = "zona"
    const val CAMPO_DIBUJANTE_ID = "dibujanteId"
    const val CAMPO_DIBUJANTE_NOMBRE = "dibujanteNombre"
    const val CAMPO_FECHA_DERIVACION = "fechaDerivacion"
    const val CAMPO_CAD_URL = "cadUrl"
    const val CAMPO_OBSERVACION_DIBUJO = "observacionDibujo"
    const val CAMPO_FECHA_ENTREGA_DIBUJO = "fechaEntregaDibujo"

    // Ruta y fecha de completado: compartidos con el módulo web (mismos nombres y valores).
    // Se escriben solo con update() de esos campos; tienen que coincidir con firestore.rules.
    const val CAMPO_ORDEN_RUTA = "ordenRuta"
    const val CAMPO_RUTA_DEFINIDA_POR = "rutaDefinidaPor"
    const val CAMPO_RUTA_ACTUALIZADA = "rutaActualizada"
    const val CAMPO_FECHA_COMPLETADO = "fechaCompletado"
    const val CAMPO_CLIENTE_AUSENTE_FECHA = "clienteAusenteFecha"
    /** "ALTA" | "MEDIA" | "BAJA"; solo lo escribe el supervisor. Si falta, MEDIA. */
    const val CAMPO_IMPORTANCIA = "importancia"

    // En resultados/{id}.
    const val CAMPO_FECHA = "fecha"
}

// ---------- Trabajo ----------

/**
 * Documento de "trabajos/{id}". El id del documento es [Trabajo.id], por eso no se guarda como campo.
 *
 * No incluye los campos de dibujo, de ruta ni fechaCompletado: [guardar] escribe con merge, así que quedan como estén. Si se
 * mandaran acá (aunque sea en null), cuando el inspector completa un trabajo cambiarían campos
 * además de "estado" y las reglas rechazarían la escritura.
 */
internal fun Trabajo.aMapaFirestore(): Map<String, Any?> = mapOf(
    "nroPit" to nroPit,
    "pitOrigen" to pitOrigen,
    "servicio" to servicio,
    "tipoPedido" to tipoPedido,
    "direccion" to direccion,
    "entreCalles" to entreCalles,
    "partido" to partido,
    "cliente" to cliente,
    "nroCliente" to nroCliente,
    "telefonos" to telefonos,
    "representanteTecnico" to representanteTecnico,
    "vencimiento" to Timestamp(vencimiento),
    "estado" to estado.name,
    "inspectorId" to inspectorId,
    "latitud" to latitud,
    "longitud" to longitud,
    Firestore.CAMPO_IMPORTANCIA to importancia.name
)

/** Campos de derivación a dibujo (los escribe el supervisor). */
internal fun camposDerivacionFirestore(
    dibujanteId: String,
    dibujanteNombre: String,
    fechaDerivacion: java.time.Instant
): Map<String, Any> = mapOf(
    Firestore.CAMPO_ESTADO to EstadoTrabajo.EN_DIBUJO.name,
    Firestore.CAMPO_DIBUJANTE_ID to dibujanteId,
    Firestore.CAMPO_DIBUJANTE_NOMBRE to dibujanteNombre,
    Firestore.CAMPO_FECHA_DERIVACION to Timestamp(fechaDerivacion)
)

/** Campos de entrega del dibujo (los escribe el dibujante). La observación es opcional. */
internal fun camposEntregaFirestore(
    cadUrl: String,
    observacionDibujo: String?,
    fechaEntregaDibujo: java.time.Instant
): Map<String, Any?> = mapOf(
    Firestore.CAMPO_ESTADO to EstadoTrabajo.DIBUJO_ENTREGADO.name,
    Firestore.CAMPO_CAD_URL to cadUrl,
    Firestore.CAMPO_OBSERVACION_DIBUJO to observacionDibujo,
    Firestore.CAMPO_FECHA_ENTREGA_DIBUJO to Timestamp(fechaEntregaDibujo)
)

/** Campos de ruta de un trabajo (orden null = fuera de la ruta, sin autor). */
internal fun camposRutaFirestore(
    ordenRuta: Int?,
    autor: AutorRuta,
    fecha: java.time.Instant
): Map<String, Any?> = buildMap {
    put(Firestore.CAMPO_ORDEN_RUTA, ordenRuta?.toLong())
    put(Firestore.CAMPO_RUTA_DEFINIDA_POR, if (ordenRuta == null) null else autor.name)
    put(Firestore.CAMPO_RUTA_ACTUALIZADA, Timestamp(fecha))
    // Solo el supervisor: una ruta nueva vuelve a poner como parada los trabajos con cliente ausente.
    // El inspector no puede tocar este campo al ordenar (las reglas se lo rechazarían).
    if (autor == AutorRuta.SUPERVISOR) put(Firestore.CAMPO_CLIENTE_AUSENTE_FECHA, null)
}

/** Lo escribe el inspector al registrar el resultado. */
internal fun camposCompletadoFirestore(fecha: java.time.Instant): Map<String, Any> = mapOf(
    Firestore.CAMPO_ESTADO to EstadoTrabajo.COMPLETADO.name,
    Firestore.CAMPO_FECHA_COMPLETADO to Timestamp(fecha)
)

/** Todos los campos de dibujo que tenga el trabajo (para los datos de demo, que se cargan enteros). */
internal fun Trabajo.camposDibujoFirestore(): Map<String, Any?> = buildMap {
    if (dibujanteId != null && dibujanteNombre != null && fechaDerivacion != null) {
        putAll(camposDerivacionFirestore(dibujanteId, dibujanteNombre, fechaDerivacion))
    }
    if (cadUrl != null && fechaEntregaDibujo != null) {
        putAll(camposEntregaFirestore(cadUrl, observacionDibujo, fechaEntregaDibujo))
    }
    put(Firestore.CAMPO_ESTADO, estado.name)
}

/** Devuelve null (y lo registra en el log) si el documento no existe o le faltan campos obligatorios. */
internal fun DocumentSnapshot.aTrabajo(): Trabajo? {
    if (!exists()) return null
    return try {
        Trabajo(
            id = id,
            nroPit = getString("nroPit") ?: return invalido("nroPit"),
            pitOrigen = getString("pitOrigen"),
            servicio = getString("servicio").orEmpty(),
            tipoPedido = getString("tipoPedido").orEmpty(),
            direccion = getString("direccion") ?: return invalido("direccion"),
            entreCalles = getString("entreCalles"),
            partido = getString("partido"),
            cliente = getString("cliente"),
            nroCliente = getString("nroCliente"),
            telefonos = (get("telefonos") as? List<*>)?.filterIsInstance<String>().orEmpty(),
            representanteTecnico = getString("representanteTecnico"),
            vencimiento = getTimestamp("vencimiento")?.toInstant() ?: return invalido("vencimiento"),
            estado = getString("estado")?.let { v -> EstadoTrabajo.entries.find { it.name == v } }
                ?: return invalido("estado"),
            inspectorId = getString("inspectorId"),
            latitud = getDouble("latitud"),
            longitud = getDouble("longitud"),
            importancia = getString(Firestore.CAMPO_IMPORTANCIA)
                ?.let { v -> Importancia.entries.find { it.name == v } }
                ?: Importancia.MEDIA,
            dibujanteId = getString(Firestore.CAMPO_DIBUJANTE_ID),
            dibujanteNombre = getString(Firestore.CAMPO_DIBUJANTE_NOMBRE),
            fechaDerivacion = getTimestamp(Firestore.CAMPO_FECHA_DERIVACION)?.toInstant(),
            cadUrl = getString(Firestore.CAMPO_CAD_URL),
            observacionDibujo = getString(Firestore.CAMPO_OBSERVACION_DIBUJO),
            fechaEntregaDibujo = getTimestamp(Firestore.CAMPO_FECHA_ENTREGA_DIBUJO)?.toInstant(),
            // Desde la web el número puede llegar como double (JavaScript no distingue): se acepta igual.
            ordenRuta = (get(Firestore.CAMPO_ORDEN_RUTA) as? Number)?.toInt()?.takeIf { it > 0 },
            rutaDefinidaPor = getString(Firestore.CAMPO_RUTA_DEFINIDA_POR)
                ?.let { v -> AutorRuta.entries.find { it.name == v } },
            rutaActualizada = getTimestamp(Firestore.CAMPO_RUTA_ACTUALIZADA)?.toInstant(),
            fechaCompletado = getTimestamp(Firestore.CAMPO_FECHA_COMPLETADO)?.toInstant(),
            clienteAusenteFecha = getTimestamp(Firestore.CAMPO_CLIENTE_AUSENTE_FECHA)?.toInstant()
        )
    } catch (e: RuntimeException) {
        // Por ejemplo, un campo cargado a mano con el tipo equivocado (texto en vez de fecha).
        Log.w(Firestore.TAG, "Trabajo ${reference.path} con datos inválidos; se ignora", e)
        null
    }
}

// ---------- Resultado ----------

/**
 * Documento de "resultados/{trabajoId}": hay un resultado por trabajo.
 * El estado de sincronización no se guarda: se calcula al leer (ver [aResultado]).
 *
 * Las fotos van como mapa { nombre: url }: la URL es null mientras la foto no se subió a Storage.
 * Con un mapa, el Worker actualiza solo la URL de su foto (campo fotos.{nombre}) sin pisar las demás.
 */
internal fun Resultado.aMapaFirestore(): Map<String, Any?> = mapOf(
    "trabajoId" to trabajoId,
    "inspectorId" to inspectorId,
    "inspectorNombre" to inspectorNombre,
    "veredicto" to veredicto.name,
    "observaciones" to observaciones,
    "fecha" to Timestamp(fecha),
    Firestore.CAMPO_FOTOS to fotos.associate { it.nombre to it.urlRemota }
)

/**
 * [Resultado.sync] queda PENDIENTE mientras falte algo por llegar al servidor: escrituras locales
 * que Firestore todavía no confirmó (por ejemplo, se registró sin conexión) o fotos sin subir.
 */
internal fun DocumentSnapshot.aResultado(): Resultado? {
    if (!exists()) return null
    return try {
        val fotos = leerFotos()
        Resultado(
            trabajoId = getString("trabajoId") ?: id,
            inspectorId = getString("inspectorId") ?: return invalido("inspectorId"),
            veredicto = getString("veredicto")?.let { v -> Veredicto.entries.find { it.name == v } }
                ?: return invalido("veredicto"),
            observaciones = getString("observaciones").orEmpty(),
            fecha = getTimestamp("fecha")?.toInstant() ?: return invalido("fecha"),
            sync = if (metadata.hasPendingWrites() || fotos.any { !it.subida }) {
                SyncEstado.PENDIENTE
            } else {
                SyncEstado.SINCRONIZADO
            },
            fotos = fotos,
            inspectorNombre = getString("inspectorNombre")
        )
    } catch (e: RuntimeException) {
        Log.w(Firestore.TAG, "Resultado ${reference.path} con datos inválidos; se ignora", e)
        null
    }
}

/**
 * Lee el campo "fotos" ordenado por nombre (= orden en que se sacaron).
 * También acepta el formato de la etapa anterior: una lista de URLs.
 */
private fun DocumentSnapshot.leerFotos(): List<Foto> = when (val campo = get(Firestore.CAMPO_FOTOS)) {
    is Map<*, *> -> campo.entries
        .mapNotNull { (nombre, url) ->
            (nombre as? String)?.let { Foto(nombre = it, rutaLocal = null, urlRemota = url as? String) }
        }
        .sortedBy { it.nombre }
    is List<*> -> campo.filterIsInstance<String>()
        .mapIndexed { i, url -> Foto(nombre = "foto_$i", rutaLocal = null, urlRemota = url) }
    else -> emptyList()
}

private fun DocumentSnapshot.invalido(campo: String): Nothing? {
    Log.w(Firestore.TAG, "Documento ${reference.path} sin el campo obligatorio '$campo'; se ignora")
    return null
}
