package app.fittracker.ui.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.fittracker.R
import app.fittracker.domain.Forest
import app.fittracker.ui.theme.brand

@Composable
fun ForestView(sets: Int, showCaption: Boolean = true) {
    val forest = Forest.fromSets(sets)
    val brand = MaterialTheme.brand
    Canvas(Modifier.fillMaxWidth().height(64.dp)) {
        val w = size.width
        val h = size.height
        drawCircle(brand.accent.copy(alpha = 0.8f), h * .13f, Offset(w * .77f, h * .23f))
        for (layer in 0..1) {
            val y = h * (.52f + layer * .21f)
            drawPath(Path().apply {
                moveTo(0f, y)
                cubicTo(w * .35f, y - h * .45f, w * .55f, y + h * .55f, w, y - h * .12f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }, brand.onHero.copy(alpha = .12f))
        }
        fun pine(x: Float, base: Float, height: Float, color: Color) {
            drawLine(color, Offset(x, base), Offset(x, base - height * .6f), 2.dp.toPx())
            repeat(3) { tier ->
                val top = base - height * (1f - .21f * tier)
                val radius = height * (.15f + tier * .045f)
                drawPath(Path().apply {
                    moveTo(x, top)
                    lineTo(x - radius, top + height * .44f)
                    lineTo(x + radius, top + height * .44f)
                    close()
                }, color)
            }
        }
        // Keep the clearing visible even when the lifetime count reaches thousands.
        repeat(forest.trees.coerceAtMost(18)) { i ->
            val slot = (i * 7) % 18
            val x = (.055f + slot * .046f) * w
            pine(x, h * (.75f + i % 3 * .09f), h * (.38f + (i * 3 % 5) * .085f),
                if (i % 2 == 0) Color(0xFF98D4A9) else Color(0xFF509A78))
        }
        pine(w * .92f, h * .94f, h * (.24f + forest.growth * .21f), brand.accent)
    }
    if (showCaption) ForestCaption(sets)
}

@Composable
fun ForestCaption(sets: Int) {
    val forest = Forest.fromSets(sets)
    Text(stringResource(R.string.forest, forest.trees, forest.growth, Forest.SETS_PER_TREE),
        style = MaterialTheme.typography.labelLarge)
}
