package com.stikr.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun StickerPress(saved: Int, modifier: Modifier = Modifier) {
    val delivered by animateFloatAsState(saved.toFloat(), tween(520), label = "Sticker press")
    Canvas(modifier.fillMaxWidth().height(252.dp)) {
        val travel = if (saved == 0 || delivered == saved.toFloat()) 0f else 1f - (saved - delivered).coerceIn(0f, 1f)
        val lift = sin(travel * PI).toFloat()
        val edge = size.minDimension * .58f
        val platen = Offset(size.width * .56f, size.height * .52f)
        drawCircle(DialCream, edge * .79f, platen)
        drawCircle(DialCharcoal.copy(alpha = .14f), edge * .71f, platen,
            style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        val feed = Offset(size.width * .32f, size.height * .34f)
        val inFlight = saved > 0 && delivered < saved
        val landing = if (saved == 0) feed else if (inFlight) {
            feed + (platen - feed) * travel - Offset(0f, edge * .58f * lift)
        } else platen
        rotate(if (inFlight) -18f * lift else -6f, landing) {
            val left = landing.x - edge / 2
            val top = landing.y - edge / 2
            val fold = edge * (.23f + .16f * lift)
            val sticker = Path().apply {
                moveTo(left, top)
                lineTo(left + edge, top)
                lineTo(left + edge, top + edge - fold)
                lineTo(left + edge - fold, top + edge)
                lineTo(left, top + edge)
                close()
            }
            drawPath(sticker, DialLime)
            val peel = Path().apply {
                moveTo(left + edge, top + edge - fold)
                quadraticTo(left + edge - fold, top + edge - fold * 1.15f, left + edge - fold, top + edge)
                close()
            }
            drawPath(peel, DialCream)
            drawOval(DialCharcoal, Offset(left + edge * .21f, top + edge * .35f), Size(edge * .54f, edge * .09f))
            drawOval(DialCharcoal, Offset(left + edge * .21f, top + edge * .51f), Size(edge * .37f, edge * .09f))
        }
    }
}
