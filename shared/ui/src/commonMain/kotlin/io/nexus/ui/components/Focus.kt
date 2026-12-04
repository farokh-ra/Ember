package io.nexus.ui.components

import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp

/**
 * Adds a visible 2 dp focus ring. Apply before the focusable/clickable modifier
 * so it observes the child focus target.
 */
@Composable
public fun Modifier.nexusFocusRing(shape: Shape = MaterialTheme.shapes.medium): Modifier {
    var focused by remember { mutableStateOf(false) }
    val color: Color =
        if (focused) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        }
    return this
        .onFocusChanged { focused = it.isFocused }
        .border(width = 2.dp, color = color, shape = shape)
}

/**
 * Activates [onClick] with Enter or Space while the node has focus.
 *
 * `Modifier.clickable` draws a focus ring but does not react to keys, and a
 * scrollable ancestor consumes Space before the focused row sees it. Handling
 * the event in the preview phase keeps action rows usable without a mouse.
 */
@Composable
public fun Modifier.nexusKeyActivation(onClick: () -> Unit): Modifier =
    this.onPreviewKeyEvent { event ->
        val activates =
            event.type == KeyEventType.KeyDown &&
                (event.key == Key.Enter || event.key == Key.Spacebar)
        if (activates) {
            onClick()
        }
        activates
    }
