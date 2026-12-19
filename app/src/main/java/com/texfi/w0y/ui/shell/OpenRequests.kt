package com.texfi.w0y.ui.shell

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Просьбы извне окна (уведомление плеера, виджет) к оболочке. Флаг, а не событие: на холодном
 * старте просьба приходит раньше, чем оболочка начала слушать, и событие потерялось бы.
 */
object OpenRequests {
    /** Открыть плеер; оболочка сбрасывает флаг, когда открыла. */
    val player = MutableStateFlow(false)
}
