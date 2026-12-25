package com.falloutlondon.companion

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp

/** Draw in screen coordinates. Map zoom should never shrink or enlarge pins. */
internal fun DrawScope.drawPlayer(at: Offset, rotation: Double?) {
    val d = 1.dp.toPx()
    drawCircle(Night, 15.5f*d, at)
    drawCircle(Amber, 12.5f*d, at)
    drawCircle(Night, 3.5f*d, at - Offset(0f, 4*d))
    drawRoundRect(Night, at + Offset(-7*d,d), Size(14*d,7*d), CornerRadius(3.5f*d))
    if (rotation != null) rotate(rotation.toFloat(), at) {
        val tip = Path().apply {
            moveTo(at.x, at.y - 23*d)
            lineTo(at.x + 7*d, at.y - 13*d)
            lineTo(at.x - 7*d, at.y - 13*d)
            close()
        }
        drawPath(tip, Night, style = Stroke(3*d))
        drawPath(tip, Pale)
    }
}

internal fun DrawScope.drawPin(kind: PinKind, at: Offset, selected: Boolean = false, overlapping: Boolean = false) {
    val d = 1.dp.toPx()
    val ink = if (selected) Danger else Amber
    when (kind) {
        PinKind.OBJECTIVE -> rotate(45f, at) {
            val length = if (overlapping) 32*d else 14*d
            val point = at - Offset(length/2, length/2)
            drawRect(Night, point, Size(length,length), style = Stroke(5*d))
            drawRect(if (selected) Danger else Pale, point, Size(length,length), style = Stroke(2*d))
        }
        PinKind.CUSTOM -> {
            val radius = if (overlapping) 18*d else 8*d
            drawCircle(Night, radius, at, style = Stroke(4*d))
            drawCircle(ink, radius, at, style = Stroke(2*d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4*d,3*d))))
        }
        PinKind.DOOR -> {
            val point = at - Offset(6*d,8*d)
            drawRect(Night, point, Size(12*d,16*d))
            drawRect(ink, point, Size(12*d,16*d), style = Stroke(2*d))
            drawCircle(ink, 1.5f*d, at + Offset(2*d,0f))
        }
        else -> {
            drawCircle(Night, 8*d, at)
            drawCircle(ink, 5*d, at, style = Stroke(2*d))
            if (kind == PinKind.DISCOVERED) drawCircle(ink, 3.5f*d, at)
            if (kind == PinKind.CLEARED) {
                val bend = at + Offset(-d,2*d)
                drawLine(Pale, at - Offset(3*d,0f), bend, 1.5f*d)
                drawLine(Pale, bend, at + Offset(3*d,-2*d), 1.5f*d)
            }
        }
    }
    if (selected) drawCircle(Danger, 13*d, at, style = Stroke(2*d))
}
