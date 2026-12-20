package com.example.inspectrack.domain.model

/** Quién armó la ruta de un inspector. Se guarda en Firestore con este nombre (campo rutaDefinidaPor). */
enum class AutorRuta {
    SUPERVISOR,
    INSPECTOR
}

/**
 * Orden de trabajo para la lista y el mapa: primero los que están en la ruta, por su número, y
 * después el resto, por vencimiento (el más urgente primero).
 */
fun List<Trabajo>.ordenadosPorRuta(): List<Trabajo> = sortedWith(
    compareBy<Trabajo, Int?>(nullsLast()) { it.ordenRuta }.thenBy { it.vencimiento }
)

/** ¿El supervisor armó la ruta de estos trabajos pendientes? Entonces el inspector no la puede cambiar. */
fun List<Trabajo>.rutaArmadaPorSupervisor(): Boolean =
    any { it.estado == EstadoTrabajo.PENDIENTE && it.ordenRuta != null && it.rutaDefinidaPor == AutorRuta.SUPERVISOR }

/** ¿Alguno de estos trabajos tiene número de ruta? */
fun List<Trabajo>.tieneRuta(): Boolean = any { it.ordenRuta != null }

/**
 * Parada que le toca al inspector cuando el supervisor le armó la ruta: el primer pendiente de la
 * ruta, por número, que no se marcó con el cliente ausente. null si no hay ruta del supervisor o
 * ya pasó por todas las paradas.
 */
fun List<Trabajo>.paradaActual(): Trabajo? {
    if (!rutaArmadaPorSupervisor()) return null
    return filter { it.estado == EstadoTrabajo.PENDIENTE && it.ordenRuta != null && it.clienteAusenteFecha == null }
        .minByOrNull { it.ordenRuta!! }
}

/**
 * ¿El inspector puede registrar ya el resultado de [trabajo]? La ruta del supervisor es obligatoria:
 * mientras queden paradas, solo puede registrar la parada actual o una donde el cliente estuvo
 * ausente (puede volver). Sin ruta del supervisor (o con la ruta terminada), cualquiera.
 * [pendientes] son todos los pendientes del inspector.
 */
fun puedeRegistrarEnRuta(trabajo: Trabajo, pendientes: List<Trabajo>): Boolean {
    val actual = pendientes.paradaActual() ?: return true
    return trabajo.id == actual.id || trabajo.clienteAusenteFecha != null
}
