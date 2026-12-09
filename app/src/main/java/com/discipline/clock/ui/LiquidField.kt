package com.discipline.clock.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.PowerManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
internal fun LiquidField(animate: Boolean = false, modifier: Modifier = Modifier) {
    val skin = LiquidSkins.indexOf(LocalLiquidSkin.current)
    val context = LocalContext.current
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    var interactive by remember(power) { mutableStateOf(power.isInteractive) }
    var elapsed by remember(skin) { mutableFloatStateOf(0f) }
    DisposableEffect(context, power) {
        val screen = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                interactive = power.isInteractive
            }
        }
        ContextCompat.registerReceiver(context, screen, IntentFilter(Intent.ACTION_SCREEN_ON).apply {
            addAction(Intent.ACTION_SCREEN_OFF)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        interactive = power.isInteractive
        onDispose { context.unregisterReceiver(screen) }
    }
    LaunchedEffect(skin, animate, interactive) {
        if (animate && interactive && (skin == 0 || skin == 3)) {
            var previous = withFrameNanos { it }
            while (interactive) {
                val frame = withFrameNanos { it }
                if (!interactive) break
                elapsed += (frame - previous) / 1_000_000_000f
                previous = frame
            }
        }
    }
    Box(modifier.fillMaxSize().drawWithCache {
        val pixelScale = density
        val width = size.width / pixelScale
        val height = size.height / pixelScale
        val wallpaper = when (skin) {
            1 -> mistWallpaper(width, height)
            2 -> silkWallpaper(width, height)
            3 -> auroraWallpaper(width, height)
            else -> meshWallpaper(width, height)
        }
        onDrawBehind {
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                val saved = canvas.save()
                canvas.clipRect(0f, 0f, size.width, size.height)
                canvas.scale(pixelScale, pixelScale)
                wallpaper(canvas, elapsed)
                canvas.restoreToCount(saved)
            }
        }
    })
}

private typealias Wallpaper = (Canvas, Float) -> Unit

private fun rgb(vararg colors: Long) = colors.map { it.toInt() }.toIntArray()

private fun gradient(colors: IntArray, stops: FloatArray? = null) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    if (colors.size == 1) color = colors[0]
    else shader = LinearGradient(0f, 0f, 1f, 0f, colors, stops, Shader.TileMode.CLAMP)
}

private fun ellipse(x: Float, y: Float, rx: Float, ry: Float, colors: IntArray, stops: FloatArray? = null) =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1f, colors, stops, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(rx, ry); postTranslate(x, y) })
        }
    }

private fun wash(width: Float, height: Float, vararg layers: Paint): Wallpaper = { canvas, _ ->
    layers.forEach { canvas.drawRect(0f, 0f, width, height, it) }
}

private fun bitmapLayer(bounds: RectF, sigma: Float = 0f, scale: Float = 1f, draw: (Canvas) -> Unit): Wallpaper {
    val bitmap = Bitmap.createBitmap(ceil(bounds.width() * scale).toInt().coerceAtLeast(1),
        ceil(bounds.height() * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    Canvas(bitmap).apply {
        scale(scale, scale)
        translate(-bounds.left, -bounds.top)
        draw(this)
    }
    if (sigma > 0f) blurBitmap(bitmap, sigma)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    val destination = RectF(bounds.left, bounds.top, bounds.left + bitmap.width / scale, bounds.top + bitmap.height / scale)
    return { canvas, _ -> canvas.drawBitmap(bitmap, null, destination, paint) }
}

private fun blurBitmap(bitmap: Bitmap, sigma: Float) {
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height)
    val channel = IntArray(pixels.size)
    val intermediate = IntArray(pixels.size)
    val filtered = IntArray(pixels.size)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    val radius = (sqrt(4f * sigma * sigma + 1f).roundToInt() - 1) / 2
    fun filter(shift: Int, premultiply: Boolean) {
        for (index in pixels.indices) {
            val pixel = pixels[index]
            val value = (pixel ushr shift) and 255
            channel[index] = if (premultiply) value * (pixel ushr 24) else value
        }
        repeat(3) {
            for (row in 0 until height) blurLine(channel, intermediate, row * width, 1, width, radius)
            for (column in 0 until width) blurLine(intermediate, channel, column, width, height, radius)
        }
        for (index in pixels.indices) {
            val alpha = filtered[index] ushr 24
            val value = if (!premultiply) channel[index] else if (alpha == 0) 0
                else ((channel[index] + alpha / 2) / alpha).coerceAtMost(255)
            filtered[index] = filtered[index] or (value shl shift)
        }
    }
    filter(24, false)
    filter(16, true)
    filter(8, true)
    filter(0, true)
    bitmap.setPixels(filtered, 0, width, 0, 0, width, height)
}

private fun blurLine(source: IntArray, target: IntArray, offset: Int, stride: Int, length: Int, radius: Int) {
    val count = 2 * radius + 1
    var sum = 0
    for (position in 0 until minOf(length, radius + 1)) sum += source[offset + position * stride]
    for (position in 0 until length) {
        target[offset + position * stride] = (sum + count / 2) / count
        if (position >= radius) sum -= source[offset + (position - radius) * stride]
        if (position + radius + 1 < length) sum += source[offset + (position + radius + 1) * stride]
    }
}

private fun animateLayer(
    canvas: Canvas, layer: Wallpaper, amount: Float, width: Float, height: Float,
    left: Float, top: Float, fromX: Float, toX: Float, fromY: Float, toY: Float,
    fromAngle: Float, toAngle: Float, fromScale: Float, toScale: Float
) {
    fun blend(from: Float, to: Float) = from + (to - from) * amount
    val saved = canvas.save()
    canvas.translate(left + blend(fromX, toX) * width, top + blend(fromY, toY) * height)
    canvas.rotate(blend(fromAngle, toAngle), width / 2f, height / 2f)
    val scale = blend(fromScale, toScale)
    canvas.scale(scale, scale, width / 2f, height / 2f)
    layer(canvas, 0f)
    canvas.restoreToCount(saved)
}

private val cssEase = androidx.compose.animation.core.CubicBezierEasing(.42f, 0f, .58f, 1f)

private fun alternate(seconds: Float, duration: Float): Float {
    val phase = seconds % (2f * duration) / duration
    return cssEase.transform(if (phase <= 1f) phase else 2f - phase)
}

private const val UpperRibbon = "M-65 353 C28 360 45 215 169 223 S325 207 485 119"
private const val MiddleRibbon = "M-65 425 C44 398 91 470 192 491 S361 510 485 449"
private const val LowerRibbon = "M-65 678 C65 706 99 572 231 593 S384 615 485 558"

// The soft body carries the color. The narrow ridge and its shaded shoulder give the
// rounded glass edge a feature to bend, even where the rest of the wallpaper is diffuse.
private fun silkLight(
    width: Float, height: Float, curve: String, body: Long, ridge: Long, shade: Long,
    offsetY: Float = 0f, driftSeconds: Float = 0f, phase: Float = 0f
): Wallpaper {
    val path = svgPath(curve).apply {
        transform(Matrix().apply {
            setScale(width / 420f, height / 850f)
            postTranslate(0f, offsetY * height)
        })
    }
    val bounds = RectF().apply {
        path.computeBounds(this, true)
        inset(-76f, -76f)
    }
    fun stroke(color: Long, thickness: Float, softness: Float): Paint {
        val argb = color.toInt()
        val alpha = argb ushr 24
        fun opacity(strength: Float) = (argb and 0x00FFFFFF) or ((alpha * strength).roundToInt() shl 24)
        return gradient(
            intArrayOf(opacity(.62f), argb, opacity(.63f), opacity(.94f), opacity(.55f)),
            floatArrayOf(0f, .24f, .50f, .78f, 1f)
        ).apply {
            linear(0f, 0f, width, 0f)
            style = Paint.Style.STROKE
            strokeWidth = thickness
            maskFilter = BlurMaskFilter(softness, BlurMaskFilter.Blur.NORMAL)
        }
    }
    val ribbon = bitmapLayer(bounds, scale = 2f) { canvas ->
        val checkpoint = canvas.save()
        canvas.translate(0f, 11f)
        canvas.drawPath(path, stroke(body, 52f, 19f))
        canvas.restoreToCount(checkpoint)
        val shoulder = canvas.save()
        canvas.translate(0f, 3.6f)
        canvas.drawPath(path, stroke(shade, 3.8f, 2.2f))
        canvas.restoreToCount(shoulder)
        canvas.drawPath(path, stroke(ridge, 7f, 4.5f).apply { alpha = 66 })
        canvas.drawPath(path, stroke(ridge, 2.45f, .65f))
    }
    if (driftSeconds == 0f) return ribbon
    return { canvas, seconds ->
        val drift = alternate(seconds + phase, driftSeconds) - .5f
        val checkpoint = canvas.save()
        canvas.translate(width * .026f * drift, height * .025f * drift)
        canvas.rotate(1.5f * drift, width / 2f, height / 2f)
        ribbon(canvas, seconds)
        canvas.restoreToCount(checkpoint)
    }
}

private fun meshWallpaper(width: Float, height: Float): Wallpaper {
    val base = wash(width, height, gradient(rgb(0xFFE1E9F2)))
    val blobWidth = width * 1.10f
    val blobHeight = height * .62f
    if (blobWidth <= 0f || blobHeight <= 0f) return base
    val layers = listOf(
        meshBlob(blobWidth, blobHeight, rgb(0xFF9DCDE8, 0xFFB7DEF0, 0x00B7DEF0), .05f, .38f, .70f),
        meshBlob(blobWidth, blobHeight, rgb(0xFFEEB4A6, 0xFFF6D2C4, 0x00F6D2C4), 0f, .32f, .70f),
        meshBlob(blobWidth, blobHeight, rgb(0xFFADA5D1, 0xFFCEC9E9, 0x00CEC9E9), 0f, .35f, .71f),
        meshBlob(blobWidth, blobHeight, rgb(0xFFFFFFFF, 0xFFFFFDF5, 0x00FFFDF5), .12f, .38f, .72f)
    )
    val positions = listOf(-.48f to -.15f, .34f to .19f, -.40f to .53f, .25f to -.32f)
    val offsets = listOf(0f, 11f, 19f, 7f)
    val blue = silkLight(width, height, UpperRibbon, 0x449BD5EF, 0xA2E8F9FF, 0x38577F9C,
        driftSeconds = 41f, phase = 8f)
    val peach = silkLight(width, height, MiddleRibbon, 0x48FFC8A9, 0xADFFF3DC, 0x3C996466,
        driftSeconds = 49f, phase = 17f)
    val pearl = silkLight(width, height, LowerRibbon, 0x58F6F4FF, 0xBAFFFCF8, 0x4067649A,
        driftSeconds = 55f, phase = 39f)
    return { canvas, seconds ->
        base(canvas, seconds)
        layers.forEachIndexed { index, layer ->
            val (left, top) = positions[index]
            animateLayer(canvas, layer, alternate(seconds + offsets[index], 29f), blobWidth, blobHeight,
                left * width, top * height, -.02f, .08f, -.03f, .07f, -7f, 9f, .97f, 1.12f)
        }
        blue(canvas, seconds)
        peach(canvas, seconds)
        pearl(canvas, seconds)
    }
}

private fun meshBlob(width: Float, height: Float, colors: IntArray, start: Float, middle: Float, end: Float): Wallpaper {
    val paint = ellipse(width / 2f, height / 2f, width / sqrt(2f), height / sqrt(2f),
        colors, floatArrayOf(start, middle, end))
    val shape = android.graphics.Path().apply {
        val corners = floatArrayOf(.44f, .56f, .62f, .38f)
        val radii = FloatArray(8) { index -> corners[index / 2] * if (index % 2 == 0) width else height }
        addRoundRect(RectF(0f, 0f, width, height), radii, android.graphics.Path.Direction.CW)
    }
    return bitmapLayer(RectF(-100f, -100f, width + 100f, height + 100f), 32f) { canvas ->
        canvas.drawPath(shape, paint)
    }
}

private fun svgPath(data: String) = PathParser().parsePathString(data).toPath().asAndroidPath()

private fun Paint.linear(x1: Float, y1: Float, x2: Float, y2: Float) {
    shader.setLocalMatrix(Matrix().apply {
        setPolyToPoly(floatArrayOf(0f, 0f, 1f, 0f), 0, floatArrayOf(x1, y1, x2, y2), 0, 2)
    })
}

private fun mistWallpaper(width: Float, height: Float): Wallpaper {
    val sky = gradient(rgb(0xFFB9DADD, 0xFFDCEBED, 0xFFF1F6F3, 0xFFD9E5E5), floatArrayOf(0f, .48f, .82f, 1f))
    sky.linear(0f, 0f, 0f, max(height, 1f))
    val base = wash(width, height, sky,
        ellipse(.60f * width, 0f, .80f * width, .36f * height, rgb(0xA6F8EACB, 0x00F8EACB), floatArrayOf(0f, .8f)),
        ellipse(.72f * width, .12f * height, .44f * width, .22f * height, rgb(0xE6FFFEF2, 0x00FFFEF2), floatArrayOf(0f, .8f)))
    val haze = bitmapLayer(RectF(-80f, 500f, 510f, 900f), 11f) { canvas ->
        val depth = gradient(rgb(0x5283AEB7, 0x0DE9F4F4)).apply {
            linear(0f, 542.0394f, 0f, 900f)
        }
        canvas.drawPath(svgPath("M-40 662 Q40 545 135 622 T300 587 T470 642 V900 H-40Z"), depth)
        canvas.drawPath(svgPath("M-40 747 Q70 643 184 725 T470 681 V900 H-40Z"),
            gradient(rgb(0x2E8EAFB4)))
    }
    val mist = silkLight(width, height, UpperRibbon, 0x467CBAC0, 0xA8E9FFFC, 0x3D477C83, offsetY = .026f)
    val ivory = silkLight(width, height, MiddleRibbon, 0x56F9E8B9, 0xBDFFFCED, 0x40687C76, offsetY = .017f)
    val lowMist = silkLight(width, height, LowerRibbon, 0x4690BFC1, 0xAAEBFDF5, 0x3A517A80, offsetY = .034f)
    return { canvas, seconds ->
        base(canvas, seconds)
        val saved = canvas.save()
        canvas.scale(width / 420f, height / 850f)
        haze(canvas, seconds)
        canvas.restoreToCount(saved)
        mist(canvas, seconds)
        ivory(canvas, seconds)
        lowMist(canvas, seconds)
    }
}

private fun silkWallpaper(width: Float, height: Float): Wallpaper {
    val extent = .34202015f * width + .9396926f * height
    val dx = extent * .34202015f
    val dy = extent * .9396926f
    val sky = gradient(rgb(0xFFE8EEEC, 0xFFF9F7F0, 0xFFDFE7E7), floatArrayOf(0f, .45f, 1f))
    sky.linear((width - dx) / 2f, (height - dy) / 2f, (width + dx) / 2f, (height + dy) / 2f)
    val base = wash(width, height, sky)
    val ribbon = bitmapLayer(RectF(-55f, -55f, 475f, 905f), 17f) { canvas ->
        val broad = gradient(rgb(0xB3B9D6D4, 0xB3FFFDF6, 0xB3D6BD8C, 0xB39DAAB5), floatArrayOf(0f, .42f, .7f, 1f)).apply {
            linear(-57.91948f, 0f, 510f, 0f)
            style = Paint.Style.STROKE
            strokeWidth = 150f
        }
        canvas.drawPath(svgPath("M510 -100 C-170 120 630 300 190 525 S-70 760 460 970"), broad)
        canvas.drawPath(svgPath("M495 -95 C-185 125 615 305 175 530 S-85 765 445 975"),
            gradient(rgb(0xD9FFFEF8)).apply { style = Paint.Style.STROKE; strokeWidth = 25f })
    }
    val scale = max(width / 420f, height / 850f)
    val celadon = silkLight(width, height, UpperRibbon, 0x499EC7C4, 0xAAE9FCF8, 0x3E577F7E, offsetY = -.018f)
    val gold = silkLight(width, height, MiddleRibbon, 0x46E8C392, 0xBEFFF4D8, 0x40977752, offsetY = .038f)
    val rose = silkLight(width, height, LowerRibbon, 0x4CD7AFC5, 0xB8FFF0F5, 0x43886A84, offsetY = -.026f)
    return { canvas, seconds ->
        base(canvas, seconds)
        val saved = canvas.save()
        canvas.translate((width - 420f * scale) / 2f, (height - 850f * scale) / 2f)
        canvas.scale(scale, scale)
        ribbon(canvas, seconds)
        canvas.restoreToCount(saved)
        celadon(canvas, seconds)
        gold(canvas, seconds)
        rose(canvas, seconds)
    }
}

private fun auroraWallpaper(width: Float, height: Float): Wallpaper {
    val base = wash(width, height, gradient(rgb(0xFF090F20)),
        ellipse(.70f * width, .65f * height, .70f * sqrt(2f) * width, .65f * sqrt(2f) * height,
            rgb(0xFF1D2444, 0x001D2444), floatArrayOf(0f, .65f)))
    val arcs = bitmapLayer(RectF(-185f, -10f, 610f, 850f), 23f) { canvas ->
        val green = gradient(rgb(0x0037DCB8, 0x8F4DE7C3, 0x143889AD), floatArrayOf(0f, .45f, 1f)).apply {
            val spanX = 570f
            val spanY = 431.426f
            val factor = 2f / (1f / (spanX * spanX) + 1f / (spanY * spanY))
            linear(-80f, 110f, -80f + factor / spanX, 110f + factor / spanY)
            style = Paint.Style.STROKE
            strokeWidth = 65f
        }
        canvas.drawPath(svgPath("M-80 530 C230 620 52 150 490 110"), green)
        canvas.drawPath(svgPath("M-70 720 C370 760 140 340 500 310"),
            gradient(rgb(0x619473D6)).apply { style = Paint.Style.STROKE; strokeWidth = 52f })
    }
    val layer: Wallpaper = { canvas, seconds ->
        val saved = canvas.save()
        canvas.scale(width / 420f, height / 850f)
        arcs(canvas, seconds)
        canvas.restoreToCount(saved)
    }
    val stars = bitmapLayer(RectF(0f, 0f, width, height)) { canvas ->
        fun tile(x: Int, y: Int, stepX: Int, stepY: Int, inner: Float, outer: Float, color: Int, clear: Int) {
            val paint = ellipse(0f, 0f, outer, outer, intArrayOf(color, clear), floatArrayOf(inner / outer, 1f))
            for (column in x until ceil(width).toInt() step stepX) {
                for (row in y until ceil(height).toInt() step stepY) {
                    val save = canvas.save()
                    canvas.translate(column.toFloat(), row.toFloat())
                    canvas.drawRect(-outer, -outer, outer, outer, paint)
                    canvas.restoreToCount(save)
                }
            }
        }
        tile(17, 31, 137, 193, .55f, .9f, 0x3EDCECFF, 0x00DCECFF)
        tile(91, 113, 211, 277, .45f, .8f, 0x32E9E4FF, 0x00E9E4FF)
    }
    val teal = silkLight(width, height, UpperRibbon, 0x44219687, 0x6F6EEAD0, 0x6030616E,
        offsetY = .012f, driftSeconds = 47f, phase = 14f)
    val violet = silkLight(width, height, MiddleRibbon, 0x4A7050C5, 0x709E86E2, 0x68141834,
        offsetY = -.031f, driftSeconds = 54f, phase = 29f)
    val gold = silkLight(width, height, LowerRibbon, 0x247E6A64, 0x59E1BA8C, 0x68151729,
        offsetY = .023f, driftSeconds = 61f, phase = 44f)
    return { canvas, seconds ->
        base(canvas, seconds)
        animateLayer(canvas, layer, alternate(seconds, 34f), width, height,
            0f, 0f, -.03f, .04f, .02f, -.03f, -5f, 6f, 1.08f, 1.18f)
        teal(canvas, seconds)
        violet(canvas, seconds)
        gold(canvas, seconds)
        stars(canvas, seconds)
    }
}
