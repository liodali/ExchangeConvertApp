package dali.hamza.echangecurrencyapp.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws a widget's chart as a **sparkline**: the daily series as one
 * line with a soft fill under it and a dot on the last rate — the dot
 * wears a faint halo, as in the reference design.
 *
 * RemoteViews cannot draw shapes, so the chart is rendered to a bitmap at
 * refresh time and served through `ImageProvider(Bitmap)`. It is sized in
 * real pixels for the box it is shown in, so it is never scaled.
 */
object SparklineRenderer {

    private const val STROKE_DP = 1.75f
    private const val HALO_MAX_DP = 9f

    /** The halo never takes more of the chart's short side than this. */
    private const val HALO_SHARE = 0.2f
    private const val CORE_SHARE = 0.45f
    private const val HALO_ALPHA = 0x38

    /**
     * @param values the rates in day order; fewer than two draws an empty bitmap.
     * @param widthPx,[heightPx] the box the chart is shown in, in pixels.
     * @param lineArgb the line's colour and the dot's — the theme accent
     * when the line rises over the range, the negative tint when it falls.
     * @param fillArgb the colour under the line where it meets it; it
     * fades to nothing at the bottom.
     */
    fun render(
        values: List<Double>,
        widthPx: Int,
        heightPx: Int,
        lineArgb: Int,
        fillArgb: Int,
        density: Float,
    ): Bitmap {
        val width = widthPx.coerceAtLeast(2)
        val height = heightPx.coerceAtLeast(2)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        if (values.size < 2) return bitmap

        val stroke = (STROKE_DP * density).coerceAtLeast(1f)
        // the dot on the last rate is a core in a halo; a short chart gets a smaller one
        val halo = min(HALO_MAX_DP * density, min(width, height) * HALO_SHARE)
        val core = halo * CORE_SHARE
        // keep the halo (and the stroke) inside the bitmap
        val inset = halo + stroke / 2f
        val low = values.minOrNull() ?: return bitmap
        val high = values.maxOrNull() ?: return bitmap
        val span = high - low
        val stepX = (width - 2 * inset) / (values.size - 1)

        fun x(index: Int): Float = inset + index * stepX
        // a flat series sits in the middle; the line hugs the top and
        // bottom edges of the box otherwise
        fun y(value: Double): Float = when {
            span <= 0.0 -> height / 2f
            else -> inset + ((height - 2 * inset) * (1 - (value - low) / span)).toFloat()
        }

        val line = Path()
        line.moveTo(x(0), y(values.first()))
        for (index in 1 until values.size) {
            line.lineTo(x(index), y(values[index]))
        }

        val canvas = Canvas(bitmap)
        val fill = Path(line).apply {
            lineTo(x(values.lastIndex), height.toFloat())
            lineTo(x(0), height.toFloat())
            close()
        }
        canvas.drawPath(
            fill,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    height.toFloat(),
                    fillArgb,
                    fillArgb and 0x00FFFFFF,
                    Shader.TileMode.CLAMP,
                )
            },
        )

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineArgb
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(line, paint)

        val lastX = x(values.lastIndex)
        val lastY = y(values.last())
        canvas.drawCircle(
            lastX,
            lastY,
            halo,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (lineArgb and 0x00FFFFFF) or (HALO_ALPHA shl 24) },
        )
        canvas.drawCircle(lastX, lastY, core, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lineArgb })
        return bitmap
    }
}

/**
 * The refresh button: a round disc with a clockwise arrow, drawn to a
 * bitmap — the same on every launcher, whatever font a glyph would have
 * come from.
 */
object RefreshIconRenderer {

    /**
     * @param sizePx the disc's diameter in pixels.
     * @param discArgb the disc's colour.
     * @param iconArgb the arrow's colour.
     */
    fun render(sizePx: Int, discArgb: Int, iconArgb: Int, density: Float): Bitmap {
        val size = sizePx.coerceAtLeast(2)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val center = size / 2f
        canvas.drawCircle(center, center, size / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = discArgb })

        // the arrow: a ring open at the top right, with a head on its end
        val radius = 4.6f * density
        val stroke = (1.8f * density).coerceAtLeast(1f)
        val startAngle = 10f
        val sweepAngle = 300f
        canvas.drawArc(
            RectF(center - radius, center - radius, center + radius, center + radius),
            startAngle,
            sweepAngle,
            false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = iconArgb
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
            },
        )

        // the head sits on the arc's end and points the way the arc turns
        val angle = Math.toRadians((startAngle + sweepAngle).toDouble())
        val tipX = center + radius * cos(angle).toFloat()
        val tipY = center + radius * sin(angle).toFloat()
        val tangentX = -sin(angle).toFloat()
        val tangentY = cos(angle).toFloat()
        val normalX = cos(angle).toFloat()
        val normalY = sin(angle).toFloat()
        val length = 4.2f * density
        val halfWidth = 3.4f * density
        val head = Path().apply {
            moveTo(tipX + tangentX * length, tipY + tangentY * length)
            lineTo(tipX + normalX * halfWidth, tipY + normalY * halfWidth)
            lineTo(tipX - normalX * halfWidth, tipY - normalY * halfWidth)
            close()
        }
        canvas.drawPath(head, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = iconArgb })
        return bitmap
    }
}
