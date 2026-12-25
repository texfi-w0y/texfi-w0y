package com.texfi.w0y.desktop

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import java.awt.Color
import java.awt.Window
import javax.swing.JFrame

/** Рамка окна в тон листу. Не вышло: остаётся системная, приложению это не мешает. */
object WindowLook {
    private interface Dwm : Library {
        fun DwmSetWindowAttribute(hwnd: Pointer, attribute: Int, value: IntByReference, size: Int): Int
    }

    private val dwm by lazy { runCatching { Native.load("dwmapi", Dwm::class.java) }.getOrNull() }

    fun apply(window: Window) {
        runCatching {
            val bg = C.Background
            val r = (bg.red * 255).toInt(); val g = (bg.green * 255).toInt(); val b = (bg.blue * 255).toInt()
            // Пока не нарисован первый кадр и при растягивании окна видна подложка: пусть она будет того же цвета.
            window.background = Color(r, g, b)
            if (Platform.isMac && window is JFrame) {
                window.rootPane.putClientProperty("apple.awt.fullWindowContent", true)
                window.rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
                window.rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
                window.rootPane.putClientProperty("apple.awt.windowAppearance", if (C.isLight) "NSAppearanceNameVibrantLight" else "NSAppearanceNameVibrantDark")
            }
            if (Platform.isWindows) {
                val hwnd = Native.getComponentPointer(window) ?: return
                dwm?.DwmSetWindowAttribute(hwnd, 20, IntByReference(if (C.isLight) 0 else 1), 4) // тёмные кнопки, Windows 10 2004+
                dwm?.DwmSetWindowAttribute(hwnd, 35, IntByReference((b shl 16) or (g shl 8) or r), 4) // цвет заголовка, Windows 11
            }
        }
    }
}
