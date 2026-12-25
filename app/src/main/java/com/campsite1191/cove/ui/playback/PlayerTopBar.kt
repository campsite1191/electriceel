package com.campsite1191.cove.ui.playback

import android.text.Spanned
import android.text.style.ForegroundColorSpan
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.campsite1191.cove.R
import com.campsite1191.cove.playback.ui.PlaybackController
import com.campsite1191.cove.ui.components.CoveTheme

/**
 * State of the Compose top bar over the Cove player, updated by ComposePlaybackController with what
 * the player glue holds: the title and the metadata line (with its icon spans).
 */
@androidx.compose.runtime.Stable
class PlayerTopBarState {
    var title by mutableStateOf("")
    var subtitle by mutableStateOf<CharSequence?>(null)
    var trailingInsetPx by mutableIntStateOf(0)
}

/** Sets the top bar content. For the Java side (ComposePlaybackController), which owns the player. */
fun ComposeView.setPlayerTopBarContent(state: PlayerTopBarState) {
    setContent {
        CoveTheme {
            PlayerTopBar(state)
        }
    }
}

/**
 * The top bar of the Cove player: title over the metadata line, at the player's margin. The
 * corner clock isn't here: it keeps its own view over the scrim (see playback_host.xml).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerTopBar(state: PlayerTopBarState) {
    val colorScheme = MaterialTheme.colorScheme
    val titleStyle = MaterialTheme.typography.headlineSmallEmphasized
    val metaStyle = MaterialTheme.typography.bodyLarge

    val baseMargin = dimensionResource(R.dimen.player_margin)
    val trailingInset = with(LocalDensity.current) { state.trailingInsetPx.toDp() }
    val endPadding = maxOf(baseMargin, trailingInset)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = baseMargin,
                end = endPadding,
                top = dimensionResource(R.dimen.player_top)
            )
    ) {
        Text(
            text = state.title,
            style = titleStyle,
            color = colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        val subtitle = state.subtitle

        if (subtitle != null) {
            Spacer(Modifier.height(dimensionResource(R.dimen.player_meta_top)))
            MetaLineText(subtitle, metaStyle, colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * One glyph of the metadata line, as MetaIconSpan draws it: the icon resource and the ink of its
 * glyph in the box (left, top, right and bottom as shares of it).
 */
private class MetaIconContent(
    val id: String,
    val iconResId: Int,
    val inkLeft: Float,
    val inkTop: Float,
    val inkRight: Float,
    val inkBottom: Float
)

/**
 * The metadata line split for Compose: the text (colors kept) and the glyphs, as inline content.
 */
private class MetaLine(
    val text: AnnotatedString,
    val icons: List<MetaIconContent>
)

/**
 * Converts the line the player builds (a Spanned: text, colored text and MetaIconSpan glyphs) into
 * an AnnotatedString, its glyph spans into inline contents.
 */
private fun CharSequence.toMetaLine(): MetaLine {
    if (this !is Spanned) {
        return MetaLine(AnnotatedString(toString()), emptyList())
    }

    val builder = AnnotatedString.Builder()
    val icons = mutableListOf<MetaIconContent>()
    var cursor = 0

    for (span in getSpans(0, length, Any::class.java).sortedBy { getSpanStart(it) }) {
        val start = getSpanStart(span).coerceIn(cursor, length)
        val end = getSpanEnd(span).coerceIn(start, length)

        if (start > cursor) {
            builder.append(subSequence(cursor, start).toString())
        }

        when (span) {
            is PlaybackController.MetaIcon -> {
                val id = "meta_icon_${span.iconResId}_$start"
                icons.add(MetaIconContent(id, span.iconResId, span.inkLeft, span.inkTop, span.inkRight, span.inkBottom))
                builder.appendInlineContent(id, subSequence(start, end).toString())
            }

            is ForegroundColorSpan -> {
                builder.pushStyle(SpanStyle(color = Color(span.foregroundColor)))
                builder.append(subSequence(start, end).toString())
                builder.pop()
            }

            else -> builder.append(subSequence(start, end).toString())
        }

        cursor = end
    }

    if (cursor < length) {
        builder.append(subSequence(cursor, length).toString())
    }

    return MetaLine(builder.toAnnotatedString(), icons)
}

@Composable
private fun MetaLineText(line: CharSequence, style: TextStyle, color: Color) {
    // remember on the line: the player makes a new one whenever the video's metadata changes
    val meta = remember(line) { line.toMetaLine() }
    val inlineContent = meta.icons.associate { icon ->
        val box = metaIconBox(style.fontSize, icon)
        // The placeholder is as wide as the ink plus the same padding for every glyph, so the optical
        // gap between an icon and the digits doesn't change with the glyph's ink width.
        val width = box * (icon.inkRight - icon.inkLeft + 2 * META_ICON_PADDING_RATIO)
        // AboveBaseline puts the box's bottom on the baseline (as the span's draw): the glyph's ink
        // bottom is still (1 - inkBottom) of the box above it, so the glyph drops by that much.
        val inkDrop = box * (1f - icon.inkBottom)
        val inkShift = box * (META_ICON_PADDING_RATIO - icon.inkLeft)

        icon.id to InlineTextContent(
            Placeholder(
                width = width,
                height = box,
                placeholderVerticalAlign = PlaceholderVerticalAlign.AboveBaseline
            )
        ) {
            MetaIconGlyph(icon.iconResId, color, box, inkShift, inkDrop)
        }
    }

    Text(
        text = meta.text,
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        inlineContent = inlineContent
    )
}

/**
 * The glyph box that makes the icon's ink as tall as the digits of the line (see
 * PlaybackController.MetaIconSpan): the cap height over the share of the box the ink fills.
 */
private fun metaIconBox(fontSize: TextUnit, icon: MetaIconContent): TextUnit = (fontSize.value * META_CAP_HEIGHT_RATIO / (icon.inkBottom - icon.inkTop)).sp

/** Roboto's cap height: the height of the digits the metadata icons sit next to. */
private const val META_CAP_HEIGHT_RATIO = 0.72f

/** The optical gap each side of a metadata glyph, as a share of its box (see MetaIconSpan). */
private const val META_ICON_PADDING_RATIO = 0.1f

@Composable
private fun MetaIconGlyph(iconResId: Int, tint: Color, box: TextUnit, inkShift: TextUnit, inkDrop: TextUnit) {
    val density = LocalDensity.current

    Box(Modifier.fillMaxSize()) {
        Icon(
            painter = painterResource(iconResId),
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(
                    x = with(density) { inkShift.toDp() },
                    y = with(density) { inkDrop.toDp() }
                )
                // A narrow glyph's placeholder (its ink plus padding) is narrower than the square box:
                // size would clamp the box to that width and Icon's ContentScale.Fit would shrink the
                // glyph into it. Unbounded wrap keeps the square and aligns it to the placeholder's
                // start, as MetaIconSpan draws it.
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .size(with(density) { box.toDp() })
        )
    }
}
