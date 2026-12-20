package com.example.inspectrack.domain.model

/**
 * Importancia que le pone el supervisor a un trabajo (al importarlo o después). Es independiente
 * del vencimiento. Se guarda en Firestore con este nombre (campo importancia); si falta, es MEDIA.
 */
enum class Importancia(val etiqueta: String) {
    ALTA("Alta"),
    MEDIA("Media"),
    BAJA("Baja")
}
