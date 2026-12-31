package com.stikr.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp

private data class GlassScene(val origin: Offset, val size: Size)

private val GlassBackdropTexture by lazy(::makeGlassBackdrop)

internal class HomeGlassBackdrop(val neutral: Boolean = false) {
    val texture: Bitmap get() = GlassBackdropTexture
    private var scene by mutableStateOf(GlassScene(Offset.Zero, Size.Zero))

    fun place(origin: Offset, size: Size) {
        scene = GlassScene(origin, size)
    }

    fun offsetFrom(position: Offset): Offset = position - scene.origin

    fun scale(fallbackSize: Size): Offset {
        val size = scene.size.takeUnless { it == Size.Zero } ?: fallbackSize
        return Offset(size.width / texture.width, size.height / texture.height)
    }
}

internal fun Modifier.homeGlassBackdrop(backdrop: HomeGlassBackdrop): Modifier =
    if (backdrop.neutral) background(DialCharcoal) else onGloballyPositioned { coordinates ->
        val width = coordinates.size.width.toFloat()
        backdrop.place(coordinates.positionInRoot(), glassSceneSize(width, coordinates.size.height.toFloat()))
    }.drawWithCache {
        val texture = backdrop.texture
        val scene = glassSceneSize(size.width, size.height)
        val field = backdrop.textureBrush(Offset(scene.width / texture.width, scene.height / texture.height))
        onDrawBehind { drawRect(field) }
    }

private fun glassSceneSize(width: Float, height: Float) =
    Size(width.coerceAtLeast(1f), minOf(width * 1.13f, height).coerceAtLeast(1f))

@Composable
internal fun Modifier.homeGlassLens(backdrop: HomeGlassBackdrop, tint: Color): Modifier {
    if (backdrop.neutral) {
        return background(Brush.verticalGradient(listOf(Color(0xFF35342E), DialCharcoal)), CircleShape)
            .background(tint, CircleShape)
            .border(1.dp, DialCream.copy(alpha = .23f), CircleShape)
    }
    var position by remember(backdrop) { mutableStateOf(Offset.Zero) }
    val lens = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        remember(backdrop, tint) { createLens(backdrop.texture, tint) }
    } else {
        null
    }
    return onGloballyPositioned { position = it.positionInRoot() }
        .clip(CircleShape)
        .border(
            .75.dp,
            Brush.linearGradient(
                0f to Color(0xC7D4F6FF),
                .42f to Color(0x3989BFFA),
                .72f to Color(0x5FCAA4DD),
                1f to Color(0xA8CDEBF3),
            ),
            CircleShape,
        )
        .drawWithCache {
            val origin = backdrop.offsetFrom(position)
            val scale = backdrop.scale(size)
            val center = Offset(size.width / 2f, size.height / 2f)
            val zoom = 1.17f
            val fallback = backdrop.textureBrush(scale * zoom, center - (origin + center) * zoom)
            val edgeZoom = 1.62f
            val edgeSample = backdrop.textureBrush(scale * edgeZoom, center - (origin + center) * edgeZoom)
            val edgeWidth = size.minDimension * .10f
            val edgeInset = Offset(edgeWidth / 2f, edgeWidth / 2f)
            val reflection = Brush.verticalGradient(
                0f to Color(0x4E88C8FF),
                .24f to Color(0x118AC9FF),
                .69f to Color.Transparent,
                1f to Color(0x36C0A3FC),
            )
            val refraction = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && lens != null) {
                lens.brush(size, origin, scale, 1.dp.toPx())
            } else {
                null
            }
            onDrawBehind {
                if (refraction != null && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                    drawRect(refraction)
                } else {
                    drawRect(fallback)
                    drawRoundRect(
                        brush = edgeSample,
                        topLeft = edgeInset,
                        size = Size(size.width - edgeWidth, size.height - edgeWidth),
                        cornerRadius = CornerRadius((size.minDimension - edgeWidth) / 2f),
                        alpha = .54f,
                        style = Stroke(edgeWidth),
                    )
                    drawRect(tint)
                    drawRect(Color.Black.copy(alpha = .29f))
                    drawRect(reflection)
                }
            }
        }
}

private fun HomeGlassBackdrop.textureBrush(scale: Offset, translation: Offset = Offset.Zero): ShaderBrush {
    val textureShader = BitmapShader(texture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    textureShader.setLocalMatrix(Matrix().apply {
        setScale(scale.x, scale.y)
        postTranslate(translation.x, translation.y)
    })
    return ShaderBrush(textureShader)
}

/** The same small texture is drawn behind Home and sampled by every lens. */
private fun makeGlassBackdrop(): Bitmap {
    val bitmap = Bitmap.createBitmap(384, 434, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(bitmap.width.toFloat(), bitmap.height.toFloat())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val base = 0xFF101513.toInt()
    canvas.drawColor(base)
    paint.shader = RadialGradient(.94f, .22f, .85f, 0xFF235FA9.toInt(), base, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, 1f, 1f, paint)
    paint.shader = RadialGradient(.08f, .32f, .59f, 0xFF174B63.toInt(), 0x00174B63, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, 1f, 1f, paint)
    paint.shader = LinearGradient(
        .65f, .48f, .93f, -.08f,
        intArrayOf(0x007C3D68, 0xFF653652.toInt(), 0xFF43365F.toInt()),
        floatArrayOf(0f, .50f, 1f), Shader.TileMode.CLAMP,
    )
    canvas.drawPath(Path().apply {
        moveTo(.31f, .54f)
        cubicTo(.51f, .36f, .46f, .21f, .73f, .09f)
        cubicTo(.86f, .02f, .95f, .04f, 1.10f, -.12f)
        lineTo(1.12f, .17f)
        cubicTo(.90f, .19f, .72f, .20f, .68f, .34f)
        cubicTo(.62f, .46f, .43f, .49f, .31f, .54f)
        close()
    }, paint)
    paint.shader = LinearGradient(
        .93f, .04f, .51f, .40f,
        intArrayOf(0x00A0D6E3, 0x758BD0E1, 0x7DBEDCCF, 0x00BEDCCF),
        floatArrayOf(0f, .25f, .46f, 1f), Shader.TileMode.CLAMP,
    )
    canvas.drawPath(Path().apply {
        moveTo(1.06f, -.03f)
        cubicTo(.93f, .07f, .88f, .08f, .75f, .13f)
        cubicTo(.59f, .20f, .64f, .33f, .38f, .49f)
        cubicTo(.64f, .30f, .53f, .21f, .72f, .11f)
        cubicTo(.87f, .04f, .95f, .03f, 1.06f, -.03f)
        close()
    }, paint)
    paint.shader = LinearGradient(0f, .30f, 0f, .92f, 0x00101513, base, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, 1f, 1f, paint)
    return bitmap
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createLens(texture: Bitmap, tint: Color): GlassLens? =
    runCatching {
        val shader = RuntimeShader(HOME_GLASS_SHADER)
        shader.setInputShader("backdrop", BitmapShader(texture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
        shader.setFloatUniform("tint", tint.red, tint.green, tint.blue, tint.alpha)
        GlassLens(shader)
    }.getOrNull()

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class GlassLens(private val shader: RuntimeShader) {
    fun brush(size: Size, origin: Offset, scale: Offset, density: Float): ShaderBrush {
        shader.setFloatUniform("bounds", size.width, size.height)
        shader.setFloatUniform("origin", origin.x, origin.y)
        shader.setFloatUniform("sceneScale", scale.x, scale.y)
        shader.setFloatUniform("density", density)
        return ShaderBrush(shader)
    }
}

private const val HOME_GLASS_SHADER = """
    uniform shader backdrop;
    uniform float2 bounds;
    uniform float2 origin;
    uniform float2 sceneScale;
    uniform float4 tint;
    uniform float density;

    half3 sampleBackdrop(float2 point) {
        return backdrop.eval((origin + point) / sceneScale).rgb;
    }

    half4 main(float2 position) {
        float2 local = position - bounds * .5;
        float radius = min(bounds.x, bounds.y) * .5;
        float straight = bounds.x * .5 - radius;
        float2 radial = local - float2(clamp(local.x, -straight, straight), 0.0);
        float radialLength = length(radial);
        float edge = radius - radialLength;
        float2 normal = radial / max(radialLength, .001);

        // Bend the backdrop most strongly across the bevel and keep the middle clear.
        float bevel = 1.0 - smoothstep(0.0, radius * .55, edge);
        float2 bent = position - local * .10 - normal * radius * .63 * bevel * bevel;
        float blur = min(radius * .17, 4.0 * density);
        half3 color = sampleBackdrop(bent) * .40;
        color += sampleBackdrop(bent + float2(blur, blur)) * .15;
        color += sampleBackdrop(bent - float2(blur, blur)) * .15;
        color += sampleBackdrop(bent + float2(-blur, blur)) * .15;
        color += sampleBackdrop(bent + float2(blur, -blur)) * .15;
        color = mix(color, tint.rgb, tint.a) * .72;

        float light = max(dot(normal, normalize(float2(-.65, -.76))), 0.0);
        float bounce = max(dot(normal, normalize(float2(.6, .8))), 0.0);
        float highlight = exp(-max(edge, 0.0) / (2.1 * density));
        half3 outside = sampleBackdrop(position + normal * radius * .38);
        color += (outside * .42 + half3(.08, .16, .24)) * bevel * bevel;
        color += highlight * (half3(.32, .49, .58) * light + half3(.28, .17, .31) * bounce);
        return half4(clamp(color, 0.0, 1.0), 1.0);
    }
"""
