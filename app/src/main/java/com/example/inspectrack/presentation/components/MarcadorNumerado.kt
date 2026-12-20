package com.example.inspectrack.presentation.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.inspectrack.presentation.theme.PrimaryBlue
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory

/**
 * Marcador redondo con el número de parada, para el mapa. Solo se puede llamar con el mapa ya
 * inicializado (por ejemplo, dentro del contenido de GoogleMap).
 */
fun marcadorNumerado(numero: Int, color: Color, densidad: Float): BitmapDescriptor {
    val tamanio = (36 * densidad).toInt()
    val borde = 3 * densidad
    val bitmap = Bitmap.createBitmap(tamanio, tamanio, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val centro = tamanio / 2f
    val pincel = Paint(Paint.ANTI_ALIAS_FLAG)

    pincel.color = android.graphics.Color.WHITE
    canvas.drawCircle(centro, centro, centro, pincel)
    pincel.color = color.toArgb()
    canvas.drawCircle(centro, centro, centro - borde, pincel)

    pincel.color = android.graphics.Color.WHITE
    pincel.typeface = Typeface.DEFAULT_BOLD
    pincel.textAlign = Paint.Align.CENTER
    pincel.textSize = (if (numero < 100) 15 else 12) * densidad
    val y = centro - (pincel.descent() + pincel.ascent()) / 2
    canvas.drawText(numero.toString(), centro, y, pincel)

    return BitmapDescriptorFactory.fromBitmap(bitmap)
}

/** Número de parada en un círculo, para listas y tarjetas. */
@Composable
fun NumeroParada(
    numero: Int,
    modifier: Modifier = Modifier,
    color: Color = PrimaryBlue,
    tamanio: Dp = 28.dp
) {
    Box(
        modifier = modifier
            .size(tamanio)
            .background(color, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = numero.toString(),
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}
