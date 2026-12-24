package com.med.sleepmanager.ui.controller

import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** What the buttons do right now, shown at the bottom while a controller is used. */
internal enum class ControllerHint { DEFAULT, ADJUST, CHART }

/** Which kind of input is in use, and where the focus is. One per window. */
@Stable
internal class ControllerState {
    /** True after a button or D-pad press, false again after a touch. */
    var active by mutableStateOf(false)
    var hint by mutableStateOf(ControllerHint.DEFAULT)

    /** Set by the screen: -1 for the previous page, 1 for the next one. */
    var onPageShift: ((Int) -> Unit)? = null

    internal var focused: LayoutCoordinates? = null

    companion object {
        fun isController(event: KeyEvent): Boolean =
            KeyEvent.isGamepadButton(event.keyCode) ||
                event.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
                event.isFromSource(InputDevice.SOURCE_JOYSTICK) ||
                event.keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_CENTER
    }
}

internal val LocalController = staticCompositionLocalOf { ControllerState() }

private val DefaultShape = RoundedCornerShape(16.dp)

/** A clear frame around the element that A will press. Never shown for touch. */
@Composable
internal fun Modifier.focusRing(
    shape: Shape = DefaultShape,
    /** Adds a light line inside, for elements in the color of the ring itself. */
    separated: Boolean = false
): Modifier {
    val controller = LocalController.current
    var focused by remember { mutableStateOf(false) }
    val position = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val visible = focused && controller.active
    return this
        .onFocusChanged {
            focused = it.hasFocus
            if (it.hasFocus) controller.focused = position[0]
        }
        .onGloballyPositioned {
            position[0] = it
            if (focused) controller.focused = it
        }
        .then(
            if (visible) {
                Modifier
                    .border(3.dp, MaterialTheme.colorScheme.primary, shape)
                    .then(
                        if (separated) {
                            Modifier.border(6.dp, MaterialTheme.colorScheme.background, shape)
                        } else {
                            Modifier
                        }
                    )
            } else {
                Modifier
            }
        )
}

/** Lets the D-pad stop on text that has no action, so every page can be read. */
@Composable
internal fun Modifier.readable(shape: Shape = RoundedCornerShape(22.dp)): Modifier =
    if (LocalController.current.active) focusRing(shape).focusable() else this

/**
 * Scrolls through focused content taller than the screen before the focus
 * moves on, and keeps scrolling when there is nothing left to focus.
 */
@Composable
internal fun Modifier.controllerScroll(state: ScrollState): Modifier {
    val controller = LocalController.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val viewport = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val margin = 24f

    fun direction(key: Key): Int =
        when (key) {
            Key.DirectionDown -> 1
            Key.DirectionUp -> -1
            else -> 0
        }

    fun scroll(distance: Float) {
        scope.launch { state.animateScrollBy(distance) }
    }

    return this
        .onGloballyPositioned { viewport[0] = it }
        .onPreviewKeyEvent { event ->
            val direction = direction(event.key)
            val page = viewport[0]?.takeIf { it.isAttached }
            val item = controller.focused?.takeIf { it.isAttached }
            if (
                direction == 0 || event.type != KeyEventType.KeyDown ||
                page == null || item == null
            ) {
                return@onPreviewKeyEvent false
            }
            val top = page.localPositionOf(item, Offset.Zero).y
            val bottom = top + item.size.height
            val height = page.size.height.toFloat()
            val step = height * 0.7f
            when {
                direction > 0 && bottom > height + margin && state.canScrollForward -> {
                    scroll(minOf(bottom - height + margin, step))
                    true
                }
                direction < 0 && top < -margin && state.canScrollBackward -> {
                    scroll(-minOf(-top + margin, step))
                    true
                }
                else -> false
            }
        }
        .onKeyEvent { event ->
            val direction = direction(event.key)
            if (direction == 0 || event.type != KeyEventType.KeyDown) return@onKeyEvent false
            val canScroll = if (direction > 0) state.canScrollForward else state.canScrollBackward
            val moved =
                focusManager.moveFocus(
                    if (direction > 0) FocusDirection.Down else FocusDirection.Up
                )
            if (!moved && canScroll) scroll(direction * (viewport[0]?.size?.height ?: 0) * 0.5f)
            moved || canScroll
        }
}
