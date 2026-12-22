package com.idoz.taskmanager.ui.create

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Modifier

/**
 * FORM-01 : un toucher (sans glisser) en dehors de [keep] ferme le clavier et retire le focus.
 * Observé avant les enfants, sans consommer le toucher : le calendrier, les puces, etc. le reçoivent.
 */
internal fun Modifier.clearFocusOnTapOutside(focusManager: FocusManager, keep: () -> Rect?): Modifier {
    val origin = TapOrigin()
    return onGloballyPositioned { origin.coordinates = it }.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var moved = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                if (!change.pressed) break
            }
            val inWindow = origin.coordinates?.takeIf { it.isAttached }?.localToWindow(down.position)
            val bounds = keep()
            if (!moved && inWindow != null && (bounds == null || !bounds.contains(inWindow))) focusManager.clearFocus()
        }
    }
}

private class TapOrigin(var coordinates: LayoutCoordinates? = null)
