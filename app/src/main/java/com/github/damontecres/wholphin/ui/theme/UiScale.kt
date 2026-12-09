package com.github.damontecres.wholphin.ui.theme

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.github.damontecres.wholphin.BuildConfig
import com.github.damontecres.wholphin.preferences.toNavScalePercent
import com.github.damontecres.wholphin.ui.touch.touchToClick
import com.github.damontecres.wholphin.preferences.toUiScalePercent

/**
 * Scale factor for the navigation panel (side nav drawer & top tabs): icon sizes, text & widths
 *
 * 1f is the default size
 */
val LocalNavScale = compositionLocalOf { 1f }

/**
 * Applies the user's font size scale app wide (via [LocalDensity]'s font scale) and provides [LocalNavScale]
 *
 * Changes are applied immediately without restarting the app
 *
 * @param fontScalePercent the stored font scale percentage, 0 means default
 * @param navScalePercent the stored nav panel scale percentage, 0 means default
 */
@Composable
fun ProvideUiScale(
    fontScalePercent: Int,
    navScalePercent: Int,
    content: @Composable () -> Unit,
) {
    if (BuildConfig.TV_HUB) {
        ScaledContent(LocalDensity.current, fontScalePercent, navScalePercent, content)
    } else {
        // Lite build (tablet / PC window): lay the UI out on the TV's 960 dp wide canvas (1080p TV), so it
        // looks the same as on Auriga at any screen or window size
        BoxWithConstraints(Modifier.fillMaxSize().touchToClick()) {
            val base = LocalDensity.current
            val tvDensity =
                remember(constraints.maxWidth, base) {
                    if (constraints.hasBoundedWidth && constraints.maxWidth > 0) {
                        Density(density = constraints.maxWidth / TV_CANVAS_WIDTH_DP, fontScale = base.fontScale)
                    } else {
                        base
                    }
                }
            ScaledContent(tvDensity, fontScalePercent, navScalePercent, content)
        }
    }
}

/** Width of a 1080p Android TV screen in dp (1920 px at 2.0 density) */
private const val TV_CANVAS_WIDTH_DP = 960f

@Composable
private fun ScaledContent(
    density: Density,
    fontScalePercent: Int,
    navScalePercent: Int,
    content: @Composable () -> Unit,
) {
    val fontScale = fontScalePercent.toUiScalePercent() / 100f
    val navScale = navScalePercent.toNavScalePercent() / 100f
    val scaledDensity =
        remember(density, fontScale) {
            Density(density = density.density, fontScale = density.fontScale * fontScale)
        }
    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        LocalNavScale provides navScale,
        content = content,
    )
}
