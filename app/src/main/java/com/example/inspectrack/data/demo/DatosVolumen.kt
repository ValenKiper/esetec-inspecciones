package com.example.inspectrack.data.demo

import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Importancia
import com.example.inspectrack.domain.model.Resultado
import com.example.inspectrack.domain.model.SyncEstado
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Veredicto
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Volumen de trabajos de prueba para todos los inspectores (botón "Cargar datos de demo", solo
 * debug): pendientes con vencimientos e importancias variadas y completados repartidos desde el
 * 20 del mes pasado hasta hoy, para probar filtros, rutas, Realizados y la certificación web.
 *
 * Es determinístico: los ids son fijos ("vol-<inspector>-p01", "vol-<inspector>-c01"…), así que
 * cargar de nuevo pisa los mismos documentos (con vencimientos recalculados) en vez de duplicarlos.
 */
object DatosVolumen {

    const val PENDIENTES_POR_INSPECTOR = 20
    const val COMPLETADOS_POR_INSPECTOR = 25

    data class InspectorVolumen(val id: String, val nombre: String)

    data class Lote(val trabajos: List<Trabajo>, val resultados: List<Resultado>)

    private class Lugar(val direccion: String, val entreCalles: String, val latitud: Double, val longitud: Double)

    // Direcciones reales de CABA con coordenadas aproximadas (para el mapa, sin geocodificar).
    private val LUGARES = listOf(
        Lugar("Av. Corrientes 3247", "Gallo y Agüero", -34.6037, -58.4116),
        Lugar("Av. Santa Fe 3253", "Agüero y Bulnes", -34.5880, -58.4110),
        Lugar("Av. Cabildo 2040", "Mendoza y Olazábal", -34.5596, -58.4590),
        Lugar("Av. Rivadavia 5100", "Acoyte y Rojas", -34.6187, -58.4378),
        Lugar("Av. Belgrano 1650", "Solís y Entre Ríos", -34.6130, -58.3915),
        Lugar("Av. San Juan 2800", "La Rioja y Urquiza", -34.6230, -58.4045),
        Lugar("Av. Independencia 3500", "Colombres y Maza", -34.6178, -58.4150),
        Lugar("Av. Córdoba 4500", "Thames y Serrano", -34.5960, -58.4250),
        Lugar("Av. Scalabrini Ortiz 1900", "Soler y Paraguay", -34.5905, -58.4205),
        Lugar("Av. Juan B. Justo 2600", "Honduras y Gurruchaga", -34.5870, -58.4300),
        Lugar("Av. Triunvirato 4200", "Monroe y Olazábal", -34.5740, -58.4840),
        Lugar("Av. Álvarez Jonte 4300", "Bahía Blanca y Chivilcoy", -34.6110, -58.5010),
        Lugar("Av. Gaona 2900", "Terrero y Bolivia", -34.6140, -58.4670),
        Lugar("Av. Avellaneda 3100", "Bahía Blanca y Mercedes", -34.6235, -58.4900),
        Lugar("Av. Eva Perón 3600", "Lacarra y Mozart", -34.6415, -58.4720),
        Lugar("Av. Juan B. Alberdi 3000", "Carhué y Mozart", -34.6370, -58.4690),
        Lugar("Av. Asamblea 900", "Del Barco Centenera y Senillosa", -34.6325, -58.4350),
        Lugar("Av. La Plata 1500", "Cobo y Asamblea", -34.6330, -58.4240),
        Lugar("Av. Caseros 3000", "Jujuy y Catamarca", -34.6375, -58.4040),
        Lugar("Av. Montes de Oca 1100", "Brandsen y Suárez", -34.6370, -58.3770),
        Lugar("Av. Almirante Brown 1200", "Lamadrid y Pinzón", -34.6340, -58.3620),
        Lugar("Defensa 1200", "Cochabamba y San Juan", -34.6205, -58.3720),
        Lugar("Tacuarí 800", "Chile e Independencia", -34.6165, -58.3790),
        Lugar("Av. Entre Ríos 1100", "Humberto 1° y San Juan", -34.6225, -58.3915),
        Lugar("Av. Boedo 900", "Estados Unidos y Carlos Calvo", -34.6235, -58.4160),
        Lugar("Av. Sáenz 700", "Cachi y Del Barco Centenera", -34.6480, -58.4130),
        Lugar("Av. Cruz 3800", "Lacarra y Mariano Acosta", -34.6630, -58.4570),
        Lugar("Av. Riestra 5200", "Lacarra y Escalada", -34.6620, -58.4650),
        Lugar("Av. Nazca 2100", "Tinogasta y Camarones", -34.6035, -58.4760),
        Lugar("Av. San Martín 5000", "Nazca y Chivilcoy", -34.5975, -58.4880),
        Lugar("Av. Beiró 4500", "Segurola y Lope de Vega", -34.5995, -58.5070),
        Lugar("Av. Francisco Beiró 3300", "Cuenca y Mercedes", -34.6005, -58.4950),
        Lugar("Av. Díaz Vélez 4800", "Yatay y Medrano", -34.6085, -58.4280),
        Lugar("Av. Pueyrredón 1300", "Beruti y Arenales", -34.5935, -58.4010),
        Lugar("Av. Las Heras 2900", "Agüero y Sánchez de Bustamante", -34.5835, -58.4060),
        Lugar("Av. del Libertador 5700", "Olazábal y Mendoza", -34.5550, -58.4520),
        Lugar("Av. Monroe 3400", "Av. Triunvirato y Holmberg", -34.5650, -58.4750),
        Lugar("Av. Congreso 4500", "Av. de los Incas y Pinto", -34.5660, -58.4830),
        Lugar("Av. Garay 2700", "La Rioja y Urquiza", -34.6290, -58.4050),
        Lugar("Av. Jujuy 1500", "Constitución y Garay", -34.6270, -58.4050)
    )

    private val SERVICIOS = listOf(
        "Gabinete de Medición" to "Inspección inicial",
        "Caja Principal de Protección" to "Re-inspección",
        "Electricidad" to "Acometida",
        "Electricidad" to "Aumento de potencia",
        "Gabinete de Medición" to "Cambio de titular",
        "Pilar de medición" to "Inspección inicial"
    )

    private val CLIENTES = listOf(
        "Consorcio Edificio Libertad", "Panadería La Espiga", "María González", "Jorge Fernández",
        "Farmacia del Centro S.R.L.", "Talleres Norte S.A.", "Lucía Romero", "Kiosco El Rápido",
        "Club Atlético Barrial", "Hernán Castro", "Lavadero Burbujas", "Distribuidora Sur S.A."
    )

    private val OBSERVACIONES_RECHAZO = listOf(
        "Falta puesta a tierra.",
        "Gabinete sin tapa de protección.",
        "Altura del medidor fuera de norma.",
        "Conductores sin canalizar.",
        "Cliente sin documentación del instalador matriculado."
    )

    /**
     * Para cada inspector: [PENDIENTES_POR_INSPECTOR] pendientes (vencidos, que vencen en 48 h y en
     * plazo, con las tres importancias) y [COMPLETADOS_POR_INSPECTOR] completados repartidos entre el
     * 20 del mes pasado y [ahora]. [zona] define los días (horario de oficina, 8 a 18 h).
     */
    fun generar(
        inspectores: List<InspectorVolumen>,
        ahora: Instant,
        zona: ZoneId = ZoneId.of("America/Argentina/Buenos_Aires")
    ): Lote {
        val trabajos = mutableListOf<Trabajo>()
        val resultados = mutableListOf<Resultado>()
        val hoy = ahora.atZone(zona).toLocalDate()
        val desde = hoy.minusMonths(1).withDayOfMonth(20)
        val dias = ChronoUnit.DAYS.between(desde, hoy).toInt() + 1

        inspectores.sortedBy { it.id }.forEachIndexed { i, inspector ->
            val clave = inspector.id
            repeat(PENDIENTES_POR_INSPECTOR) { n ->
                val vencimiento = when {
                    n < 4 -> ahora.minus((n + 1) * 20L, ChronoUnit.HOURS)       // vencidos
                    n < 9 -> ahora.plus((n - 3) * 8L, ChronoUnit.HOURS)         // vencen en 48 h
                    else -> ahora.plus((n - 6) * 1L, ChronoUnit.DAYS)            // en plazo
                }
                trabajos += trabajo(
                    id = "vol-$clave-p%02d".format(n + 1),
                    pit = "27%02d%03d1".format(i % 100, n),
                    indice = i * 7 + n,
                    vencimiento = vencimiento,
                    estado = EstadoTrabajo.PENDIENTE,
                    inspectorId = inspector.id,
                    importancia = importancia(n)
                )
            }
            repeat(COMPLETADOS_POR_INSPECTOR) { n ->
                val dia: LocalDate = desde.plusDays(((n * dias) / COMPLETADOS_POR_INSPECTOR).toLong())
                var fecha = dia.atTime(8 + (n * 3 + i) % 10, (n * 17) % 60).atZone(zona).toInstant()
                if (fecha.isAfter(ahora)) fecha = ahora.minus((n + 1) * 10L, ChronoUnit.MINUTES)
                val id = "vol-$clave-c%02d".format(n + 1)
                val rechazado = n % 6 == 5
                trabajos += trabajo(
                    id = id,
                    pit = "27%02d%03d2".format(i % 100, n),
                    indice = i * 11 + n + 3,
                    vencimiento = fecha.plus(2, ChronoUnit.DAYS),
                    estado = EstadoTrabajo.COMPLETADO,
                    inspectorId = inspector.id,
                    importancia = importancia(n + 1)
                ).copy(fechaCompletado = fecha)
                resultados += Resultado(
                    trabajoId = id,
                    inspectorId = inspector.id,
                    veredicto = if (rechazado) Veredicto.RECHAZADO else Veredicto.APROBADO,
                    observaciones = if (rechazado) OBSERVACIONES_RECHAZO[n % OBSERVACIONES_RECHAZO.size] else "Instalación conforme.",
                    fecha = fecha,
                    sync = SyncEstado.SINCRONIZADO,
                    fotos = emptyList(),
                    inspectorNombre = inspector.nombre
                )
            }
        }
        return Lote(trabajos, resultados)
    }

    /** Mezcla de importancias: más medias que altas o bajas. */
    private fun importancia(n: Int): Importancia = when (n % 5) {
        0 -> Importancia.ALTA
        3 -> Importancia.BAJA
        else -> Importancia.MEDIA
    }

    private fun trabajo(
        id: String,
        pit: String,
        indice: Int,
        vencimiento: Instant,
        estado: EstadoTrabajo,
        inspectorId: String,
        importancia: Importancia
    ): Trabajo {
        val lugar = LUGARES[indice % LUGARES.size]
        val (servicio, tipo) = SERVICIOS[indice % SERVICIOS.size]
        return Trabajo(
            id = id,
            nroPit = pit,
            pitOrigen = null,
            servicio = servicio,
            tipoPedido = tipo,
            direccion = lugar.direccion,
            entreCalles = lugar.entreCalles,
            partido = "CABA",
            cliente = CLIENTES[indice % CLIENTES.size],
            nroCliente = "CLI-%05d".format(10000 + indice * 37),
            telefonos = listOf("11%08d".format(40000000 + indice * 12345)),
            representanteTecnico = null,
            vencimiento = vencimiento,
            estado = estado,
            inspectorId = inspectorId,
            // Un corrimiento chico por trabajo, para que dos con la misma dirección no se tapen en el mapa.
            latitud = lugar.latitud + (indice % 5) * 0.0004,
            longitud = lugar.longitud + (indice % 3) * 0.0004,
            importancia = importancia
        )
    }
}
