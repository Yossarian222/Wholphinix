package com.github.damontecres.wholphin.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.LocalTextStyle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.github.damontecres.wholphin.R
import com.github.damontecres.wholphin.ui.PreviewTvSpec
import com.github.damontecres.wholphin.ui.isNotNullOrBlank
import com.github.damontecres.wholphin.ui.theme.WholphinTheme
import java.util.Locale

val FilledStarColor = Color(0xFFFFC700)
val EmptyStarColor = Color(0xFF5D4A0A)

@Composable
fun SimpleStarRating(
    communityRating: Float?,
    modifier: Modifier = Modifier,
) = CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    SimpleStarRating(
        text = communityRating?.let { String.format(Locale.getDefault(), "%.1f", it) },
        modifier = modifier,
    )
}

@Composable
fun SimpleStarRating(
    text: String?,
    modifier: Modifier = Modifier,
    starColor: Color = FilledStarColor,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        if (text.isNotNullOrBlank()) {
            Text(
                text = text,
                maxLines = 1,
                modifier = Modifier,
            )
            val height = with(LocalDensity.current) { LocalTextStyle.current.fontSize.toDp() }
            Icon(
                imageVector = Icons.Filled.Star,
                tint = starColor,
                contentDescription = null,
                modifier = Modifier.height(height),
            )
        }
    }
}

// ČSFD colours: red for 70%+, blue for 30-69%, dark grey ("odpad") below 30%
val CsfdRed = Color(0xFFBA0305)

// Darker ČSFD red behind white text, e.g. the stream labels in the details
val CsfdDarkRed = Color(0xFF8A0F12)
private val CsfdBlue = Color(0xFF658DB4)
private val CsfdGrey = Color(0xFF535353)

fun csfdColor(percent: Int): Color =
    when {
        percent >= 70 -> CsfdRed
        percent >= 30 -> CsfdBlue
        else -> CsfdGrey
    }

fun csfdInlineContentId(percent: Int) = "csfd:${percent.coerceIn(0, 100)}"

/**
 * ČSFD style rating: percentage in a rounded square coloured by the rating
 */
@Composable
fun CsfdRating(
    percent: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .clip(RoundedCornerShape(4.dp))
                .background(csfdColor(percent)),
    ) {
        Text(
            text = "$percent%",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            fontSize = with(LocalDensity.current) { (LocalTextStyle.current.fontSize.toDp() * .8f).toSp() },
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/**
 * IMDb's yellow "IMDb" logo badge
 */
@Composable
fun ImdbBadge(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFFF5C518)),
    ) {
        val maxSize = with(LocalDensity.current) { (LocalTextStyle.current.fontSize.toDp() * .8f).toSp() }
        // Shrinks to fit the badge, the whole "IMDb" is always shown (fonts differ in width between devices)
        BasicText(
            text = "IMDb",
            style = TextStyle(color = Color.Black, fontWeight = FontWeight.Black),
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = maxSize, stepSize = .5.sp),
            modifier = Modifier.padding(horizontal = 3.dp),
        )
    }
}

@Composable
fun TomatoRating(
    rating: Float?,
    modifier: Modifier = Modifier,
    threshold: Float = 60f,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        if (rating != null) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                Text(
                    text = rating.toInt().toString() + "%",
                    maxLines = 1,
                    modifier = Modifier,
                )
            }
            val height = with(LocalDensity.current) { LocalTextStyle.current.fontSize.toDp() * .8f }
            Icon(
                painter =
                    painterResource(
                        if (rating >= threshold) {
                            R.drawable.ic_rotten_tomatoes_fresh
                        } else {
                            R.drawable.ic_rotten_tomatoes_rotten
                        },
                    ),
                contentDescription = null,
                modifier = Modifier.height(height),
                tint = Color.Unspecified,
            )
        }
    }
}

@PreviewTvSpec
@Composable
private fun SimpleStarRatingPreview() {
    WholphinTheme {
        Column {
            SimpleStarRating(7.5f, Modifier.height(32.dp))
            TomatoRating(75f)
            SimpleStarRating(7.5f, Modifier.height(20.dp))
            SimpleStarRating("", Modifier.height(32.dp))
            TomatoRating(75f)
            TomatoRating(40f)
            TomatoRating(3f)
        }
    }
}
