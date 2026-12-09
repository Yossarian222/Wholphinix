package com.github.damontecres.wholphin.ui.touch

import android.view.View
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.window.DialogProperties
import com.github.damontecres.wholphin.BuildConfig

/*
 * Dotyk a myš pre Wholphinix Lite (tablet / PC).
 *
 * TV komponenty (androidx.tv.material3 Surface, Card, Button, ListItem…) reagujú len na D-pad: klik majú iba
 * v semantike (onClick / onLongClick), nie v pointer vstupe. Tento modifier preto ťuknutie, ktoré nikto iný
 * nespotreboval (scroll, TextField, foundation clickable), preloží na semantickú akciu prvku pod prstom:
 * najprv mu dá fokus, potom klikne. Dlhé podržanie alebo pravé tlačidlo myši = long click.
 * V TV builde (TV_HUB) nerobí nič.
 */

private class CoordsHolder {
    var coords: LayoutCoordinates? = null
}

@Composable
fun Modifier.touchToClick(): Modifier {
    if (BuildConfig.TV_HUB) return this
    val view = LocalView.current
    val holder = remember { CoordsHolder() }
    return this
        .onGloballyPositioned { holder.coords = it }
        .pointerInput(view) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                val secondary = down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed
                var moved = false
                var up: PointerInputChange? = null
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                    if (change.changedToUpIgnoreConsumed()) {
                        up = change
                        break
                    }
                }
                val release = up ?: return@awaitEachGesture
                if (moved || release.isConsumed) return@awaitEachGesture
                val long = secondary || release.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis
                val coords = holder.coords?.takeIf { it.isAttached } ?: return@awaitEachGesture
                if (performSemanticClick(view, coords.localToWindow(down.position), long)) release.consume()
            }
        }
}

/** Náhrada za androidx.compose.ui.window.Dialog: obsah dialógu (vlastné okno) dostane tiež [touchToClick]. */
@Composable
fun Dialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        if (BuildConfig.TV_HUB) {
            content()
        } else {
            Box(Modifier.touchToClick()) { content() }
        }
    }
}

private fun performSemanticClick(
    view: View,
    windowPos: Offset,
    long: Boolean,
): Boolean {
    val owner = (view as? RootForTest)?.semanticsOwner ?: return false
    val target = findTarget(owner.unmergedRootSemanticsNode, windowPos, long) ?: return false
    target.config.getOrNull(SemanticsActions.RequestFocus)?.action?.invoke()
    val action =
        if (long) {
            target.config.getOrNull(SemanticsActions.OnLongClick) ?: target.config.getOrNull(SemanticsActions.OnClick)
        } else {
            target.config.getOrNull(SemanticsActions.OnClick)
        }
    return action?.action?.invoke() ?: false
}

/** Najhlbší (a navrchu kreslený) prvok s klikom, ktorý obsahuje bod. */
private fun findTarget(
    node: SemanticsNode,
    pos: Offset,
    long: Boolean,
): SemanticsNode? {
    for (child in node.children.asReversed()) {
        findTarget(child, pos, long)?.let { return it }
    }
    val config = node.config
    if (config.contains(SemanticsProperties.Disabled)) return null
    val clickable =
        config.contains(SemanticsActions.OnClick) || (long && config.contains(SemanticsActions.OnLongClick))
    return node.takeIf { clickable && it.boundsInWindow.contains(pos) }
}
