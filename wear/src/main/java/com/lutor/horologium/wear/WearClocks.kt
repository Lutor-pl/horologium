package com.lutor.horologium.wear

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf

/** Ruhezustand (Display gedimmt). Timer und Stoppuhr zeigen dann nur das Nötigste in Grau. */
object Ambient {
    val on = mutableStateOf(false)
    /** Wird bei jedem Ruhezustands-Update (etwa einmal pro Minute) hochgezählt. */
    val tick = mutableIntStateOf(0)
    /** true, solange ein Bildschirm offen ist, der den Ruhezustand selbst darstellt. */
    val handled = mutableStateOf(false)
}
