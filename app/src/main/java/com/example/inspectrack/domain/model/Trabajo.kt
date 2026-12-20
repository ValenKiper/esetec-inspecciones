package com.example.inspectrack.domain.model

import java.time.Instant

data class Trabajo(
    val id: String,
    val nroPit: String,
    val pitOrigen: String?,
    val servicio: String,
    val tipoPedido: String,
    val direccion: String,
    val entreCalles: String?,
    val partido: String?,
    val cliente: String?,
    val nroCliente: String?,
    val telefonos: List<String>,
    val representanteTecnico: String?,
    val vencimiento: Instant,
    val estado: EstadoTrabajo,
    val inspectorId: String?,
    val latitud: Double?,
    val longitud: Double?,

    /** La elige el supervisor; los trabajos cargados antes de existir el campo son MEDIA. */
    val importancia: Importancia = Importancia.MEDIA,

    // ---------- Dibujo (solo trabajos derivados por el supervisor) ----------
    val dibujanteId: String? = null,
    val dibujanteNombre: String? = null,
    val fechaDerivacion: Instant? = null,
    /** Link al archivo CAD que entrega el dibujante (https://...). */
    val cadUrl: String? = null,
    val observacionDibujo: String? = null,
    val fechaEntregaDibujo: Instant? = null,

    // ---------- Ruta (orden de visita de los trabajos PENDIENTE de un inspector) ----------
    /** Posición 1..n en la ruta del inspector; null = el trabajo no está en la ruta. */
    val ordenRuta: Int? = null,
    /** Quién armó la ruta: el inspector o su supervisor (null si no hay ruta). */
    val rutaDefinidaPor: AutorRuta? = null,
    val rutaActualizada: Instant? = null,
    /**
     * Cuándo el inspector fue y el cliente no estaba. El trabajo sigue PENDIENTE (hay que volver),
     * pero en la ruta cuenta como parada salteada y el inspector sigue con la siguiente.
     */
    val clienteAusenteFecha: Instant? = null,

    /** Cuándo el inspector registró el resultado. Los trabajos viejos no lo tienen: usar Resultado.fecha. */
    val fechaCompletado: Instant? = null
)
