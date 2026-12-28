package net.ericclark.studiare.components

import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

private const val FONT_ASSET_PATH = "fonts/material_symbols_outlined.ttf"

/**
 * Codepoints into the subsetted Material Symbols Outlined variable font
 * (`assets/fonts/material_symbols_outlined.ttf`), from Google's
 * `MaterialSymbolsOutlined[FILL,GRAD,opsz,wght].codepoints`.
 *
 * Whenever you add a new constant here, regenerate the subsetted asset from
 * `tools/fonts/material_symbols_outlined_full.ttf` by running:
 * `./gradlew :app:subsetMaterialSymbols` (or `python3 tools/subset_material_symbols.py`).
 * `MaterialSymbolsFontTest` verifies during `testDebugUnitTest` that every constant below
 * exists in the bundled font.
 */
object MaterialSymbols {
    const val HOME = '\ue9b2'
    const val PUSH_PIN = '\uf10d'
    const val SCHEDULE = '\uefd6'
    const val SETTINGS = '\ue8b8'
    const val CHECK_CIRCLE = '\uf0be'
    const val PENDING = '\uef64'
    const val SIDE_NAVIGATION = '\ue9e2'
    const val GRID_VIEW = '\ue9b0'
    const val CARDS_STACK = '\uf38f'
    const val ACCOUNT_TREE = '\ue97a'
    const val LAN = '\ueb2f'
    const val VIEW_AGENDA = '\ue8e9'
    const val VIEW_COLUMN = '\ue8ec'
    const val VIEW_WEEK = '\ue8f3'
    const val YOUTUBE_SEARCHED_FOR = '\ue8fa'
    const val HISTORY = '\ue889'
    const val NOTE_STACK = '\uf562'
    const val NOTE_STACK_ADD = '\uf563'
}

/**
 * Process-wide cache of Material Symbols variable-font [Typeface] instances.
 *
 * Quantizes [fill] to 0.05 increments (`0..20`) so smooth `0f -> 1f` morph animations reuse at
 * most 21 cached instances process-wide instead of calling [Typeface.Builder.build] on every
 * animation frame and every composable instance.
 */
private object MaterialSymbolTypefaceCache {
    private const val FILL_STEPS = 20
    private val cache = ConcurrentHashMap<Long, Typeface>()

    fun get(context: Context, fill: Float, weight: Int): Typeface {
        val fillStep = (fill.coerceIn(0f, 1f) * FILL_STEPS).roundToInt()
        val safeWeight = weight.coerceIn(100, 700)
        val key = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            (safeWeight.toLong() shl 16) or fillStep.toLong()
        } else {
            0L
        }
        return cache.getOrPut(key) {
            val appAssets = context.applicationContext.assets
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val quantizedFill = fillStep / FILL_STEPS.toFloat()
                Typeface.Builder(appAssets, FONT_ASSET_PATH)
                    .setFontVariationSettings("'FILL' $quantizedFill, 'wght' $safeWeight, 'GRAD' 0")
                    .build()
            } else {
                Typeface.createFromAsset(appAssets, FONT_ASSET_PATH)
            }
        }
    }
}

/**
 * Renders one glyph from the subsetted Material Symbols variable font. [fill] (`0f` outline ->
 * `1f` filled) and [weight] are continuous axes on the font itself, so a single glyph can morph
 * between states instead of swapping between two separate icon assets.
 *
 * Drawn with a raw [android.graphics.Paint] on a [Canvas] instead of Compose's [androidx.compose.material3.Text]:
 * this font's own ascent/descent metrics (reserved for accents/descenders that a real line of text
 * needs but a single icon glyph doesn't) put noticeably more empty space above the glyph than below
 * it when laid out as text — confirmed on-device, and `includeFontPadding = false` plus a tight,
 * centered `lineHeightStyle` didn't change it, since that only trims Android's extra line-layout
 * padding, not the font's own metrics. Measuring the glyph's actual ink bounds with
 * [Paint.getTextBounds] and centering that box directly sidesteps the font metrics entirely.
 */
@Composable
fun MaterialSymbol(
    codepoint: Char,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    fill: Float = 0f,
    weight: Int = 400,
    tint: Color = LocalContentColor.current,
    autoMirrored: Boolean = false
) {
    val context = LocalContext.current
    val typeface = remember(context, fill, weight) {
        MaterialSymbolTypefaceCache.get(context, fill, weight)
    }
    val text = remember(codepoint) { codepoint.toString() }
    val tintArgb = tint.toArgb()
    // Computed here, outside the DrawScope lambda below, where plain `size` still means this
    // function's Dp parameter rather than DrawScope's own same-named Size property.
    val fontSizePx = with(LocalDensity.current) { size.toPx() }
    val mirror = autoMirrored && LocalLayoutDirection.current == LayoutDirection.Rtl
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
        }
    }
    val bounds = remember { Rect() }

    Canvas(
        modifier = modifier
            .size(size)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else Modifier
            )
    ) {
        paint.typeface = typeface
        paint.textSize = fontSizePx
        paint.color = tintArgb
        paint.getTextBounds(text, 0, text.length, bounds)
        // Centers the glyph's actual ink (bounds, relative to the baseline) in the canvas,
        // rather than trusting the font's ascent/descent to place it there on its own.
        val baselineY = this.size.height / 2f - bounds.exactCenterY()
        val drawGlyph = {
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawText(text, this.size.width / 2f, baselineY, paint)
            }
        }
        if (mirror) {
            scale(scaleX = -1f, scaleY = 1f) { drawGlyph() }
        } else {
            drawGlyph()
        }
    }
}
