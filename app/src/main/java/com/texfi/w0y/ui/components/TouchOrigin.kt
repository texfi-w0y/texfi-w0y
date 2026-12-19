package com.texfi.w0y.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Где последний раз лежал палец (в координатах окна). Панель, открытая удержанием, вылетает
 * отсюда, а не просто снизу: видно, из чего она взялась.
 */
object TouchOrigin {
    private var pos = Offset.Unspecified
    private var at = 0L

    internal fun note(p: Offset) {
        pos = p
        at = android.os.SystemClock.uptimeMillis()
    }

    /** Точка касания, если оно было только что; старое касание к открытию панели не относится. */
    fun recent(): Offset? = pos.takeIf { it.isSpecified && android.os.SystemClock.uptimeMillis() - at < FRESH_MS }

    private const val FRESH_MS = 1_500L
}

/** Смотрит касания на корне экрана, ничего у них не отнимая. Корень должен лежать во всё окно. */
fun Modifier.trackTouchOrigin(): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.firstOrNull { it.pressed }?.let { TouchOrigin.note(it.position) }
            }
        }
    }
