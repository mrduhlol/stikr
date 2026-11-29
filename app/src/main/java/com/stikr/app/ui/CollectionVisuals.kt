package com.stikr.app.ui

import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import com.stikr.app.render.StickerTypography
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.stikr.app.data.StickerPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

/** The collection's ambient surface also works behind dialogs and the pack screen. */
fun Modifier.collectionBackground(): Modifier = background(
    Brush.linearGradient(listOf(Color(0xFF141715), Color(0xFF0C0E0D), Color(0xFF12140F))),
).drawWithCache {
    val forest = Brush.radialGradient(listOf(Color(0x33374032), Color.Transparent), Offset(size.width * .5f, 0f), size.height * .72f)
    onDrawBehind { drawRect(forest) }
}

private fun coverFile(pack: StickerPack, root: File): File? =
    (pack.thumbnailImage ?: pack.stickers.firstOrNull())?.let {
        val file = if (File(it).isAbsolute) File(it) else root.resolve(pack.id).resolve(it)
        if (pack.thumbnailImage == null) File(file.parentFile, "$it.source.png").takeIf { source -> source.isFile } ?: file else file
    }

private val PackCardInk = Color(0xFF211B21)
private val PackCardDefault = Color(0xFFE5D6C8)

private data class CoverArtwork(val image: ImageBitmap, val tint: Color)

private fun coverTint(image: android.graphics.Bitmap): Color {
    var red = 0L
    var green = 0L
    var blue = 0L
    var count = 0
    val stepX = (image.width / 64).coerceAtLeast(1)
    val stepY = (image.height / 64).coerceAtLeast(1)
    for (y in 0 until image.height step stepY) {
        for (x in 0 until image.width step stepX) {
            val pixel = image.getPixel(x, y)
            if (android.graphics.Color.alpha(pixel) <= 128) continue
            red += android.graphics.Color.red(pixel)
            green += android.graphics.Color.green(pixel)
            blue += android.graphics.Color.blue(pixel)
            count++
        }
    }
    if (count == 0) return PackCardDefault

    val average = Color((red / count).toInt(), (green / count).toInt(), (blue / count).toInt())
    val paper = Color(0xFFF4E4D2)
    val minimumLuminance = 4.5f * (PackCardInk.luminance() + .05f) - .05f
    var tint = lerp(average, paper, .45f)
    while (tint.luminance() < minimumLuminance) tint = lerp(tint, paper, .10f)
    return tint
}

/** Shared by home, pack details and the confirmed-success celebration. */
@Composable
fun PackCollectionCard(pack: StickerPack, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, coverResource: Int? = null) {
    val context = LocalContext.current
    remember(context) { StickerTypography.initialize(context); true }
    val artwork by produceState<CoverArtwork?>(
        null, context, pack.id, pack.thumbnailImage, pack.stickers.firstOrNull(), pack.contentVersion, coverResource,
    ) {
        val bitmap = withContext(Dispatchers.IO) {
            if (coverResource != null) {
                BitmapFactory.decodeResource(context.resources, coverResource)
            } else {
                coverFile(pack, File(context.filesDir, "packs"))?.let {
                    BitmapFactory.decodeFile(it.path, BitmapFactory.Options().apply { inSampleSize = 2 })
                }
            }
        }
        value = withContext(Dispatchers.Default) {
            bitmap?.let { CoverArtwork(it.asImageBitmap(), coverTint(it)) }
        }
    }
    val ink = PackCardInk
    val tint = artwork?.tint ?: PackCardDefault
    val date = remember(pack.createdAt) { SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(Date(pack.createdAt)).uppercase(Locale.ENGLISH) }
    val unique = pack.displayId.ifBlank { pack.id.filter { it.isLetterOrDigit() }.takeLast(5).uppercase(Locale.ENGLISH) }
    BoxWithConstraints(modifier.fillMaxWidth().background(tint).then(if (onClick != null) Modifier.clickable(onClickLabel = "Open ${pack.name}", onClick = onClick) else Modifier)) {
        val tabWidth = minOf(124.dp, maxWidth * .5f).coerceAtLeast(78.dp)
        val titleSize = if (maxWidth >= 240.dp) 42.sp else 29.sp
        Column(Modifier.padding(8.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(3f/4f).background(tint.copy(alpha=.6f)).semantics { contentDescription = "${pack.name} thumbnail" }) {
                artwork?.let { Image(it.image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("CHECKPOINT $date", fontSize = 8.sp, lineHeight = 11.sp, color = ink)
                    Text("#$unique", fontSize = 8.sp, lineHeight = 11.sp, color = ink)
                }
                Text("${pack.stickerCount}/30", fontSize = 10.sp, color = ink)
            }
            Text(pack.name, fontSize=titleSize, lineHeight=titleSize * 1.06f, letterSpacing=(-.5).sp, fontFamily=FontFamily(StickerTypography.typeface("condensed", true)), color=ink, maxLines=3, overflow=TextOverflow.Ellipsis, modifier=Modifier.padding(top=8.dp))
            Text("by ${pack.author}", fontSize=11.sp, lineHeight=15.sp, color=ink, maxLines=2, overflow=TextOverflow.Ellipsis, modifier=Modifier.padding(top=5.dp))
            Row(Modifier.fillMaxWidth().padding(top=16.dp,bottom=3.dp), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
                Text("STIKR / ${pack.serialNumber.coerceAtLeast(1).toString().padStart(3,'0')}", fontSize=8.sp, letterSpacing=1.sp, color=ink, modifier=Modifier.weight(1f).padding(end=4.dp))
                Box(Modifier.size(27.dp).border(1.dp,ink), contentAlignment=Alignment.Center) { WhatsAppMark(Modifier.size(18.dp),ink) }
            }
        }
        Column(Modifier.width(tabWidth).background(tint, object: Shape {
            override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = Outline.Generic(Path().apply { moveTo(0f,0f); lineTo(size.width,0f); lineTo(size.width,size.height*.76f); lineTo(size.width*.88f,size.height); lineTo(0f,size.height); close() })
        }).padding(start=10.dp,top=10.dp,end=8.dp,bottom=9.dp)) {
            Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                val filled = (pack.stickerCount.coerceIn(0,30) / 30f * 25).roundToInt()
                val step = size.width / 25f
                repeat(25) { index ->
                    val x = index * step
                    drawPath(Path().apply {
                        moveTo(x, size.height); lineTo(x + step * .35f, 0f)
                        lineTo(x + step, 0f); lineTo(x + step * .65f, size.height); close()
                    }, ink.copy(alpha=if(index<filled) 1f else .25f))
                }
            }
            Text("LVL ${pack.serialNumber.coerceAtLeast(1).toString().padStart(3,'0')}",color=ink,fontSize=13.sp,lineHeight=16.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=5.dp))
        }
    }
}

@Composable
fun WhatsAppMark(modifier: Modifier = Modifier, color: Color = Color(0xFFBCC99B)) {
    val path = remember { PathParser().parsePathString("M20.5 3.5A11.9 11.9 0 0 0 1.7 17.8L0 24l6.3-1.7A12 12 0 0 0 24 11.9a11.8 11.8 0 0 0-3.5-8.4ZM12 21.9a10 10 0 0 1-5.1-1.4l-.4-.2-3.7 1 1-3.6-.3-.4A10 10 0 1 1 12 21.9Zm5.5-7.5c-.3-.1-1.8-.9-2-.9-.3-.1-.5-.1-.7.2l-.9 1.1c-.2.2-.3.2-.6.1a8.2 8.2 0 0 1-4.1-3.6c-.3-.5.3-.5.8-1.4.1-.2.1-.4 0-.6L9.1 7c-.2-.5-.5-.4-.7-.4h-.6c-.2 0-.6.1-.8.4a3.3 3.3 0 0 0-1 2.4c0 1.4 1 2.8 1.2 3 .1.2 2.1 3.3 5.1 4.6 1.9.8 2.7.9 3.6.8.6-.1 1.8-.7 2-1.4.3-.7.3-1.3.2-1.4-.1-.2-.3-.3-.6-.4Z").toPath() }
    Canvas(modifier) { withTransform({ scale(size.width/24f,size.height/24f,Offset.Zero) }) { drawPath(path,color) } }
}

internal fun slideConfirmed(position: Float, travel: Float): Boolean = travel > 0f && position / travel >= .95f

/** Drag to confirm by touch. Keyboard and TalkBack use explicit confirmation actions. */
@Composable
fun SlideExport(
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val view = LocalView.current
    var dragging by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val phase = if (dragging && !reducedMotion) {
        val waves = rememberInfiniteTransition(label="slider water")
        val value by waves.animateFloat(0f, (PI*2).toFloat(), infiniteRepeatable(tween(1600,easing=LinearEasing)),label="refraction")
        value
    } else 0f
    var width by remember { mutableFloatStateOf(0f) }
    var position by remember { mutableFloatStateOf(0f) }
    val knob = with(LocalDensity.current) { 52.dp.toPx() }
    val inset = with(LocalDensity.current) { 5.dp.toPx() }
    val travel = (width-knob-inset*2).coerceAtLeast(0f)
    val active = enabled && !busy
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val latestConfirm by rememberUpdatedState(onConfirm)
    LaunchedEffect(active) { if (!active) { position=0f; dragging=false } }
    val shape = RoundedCornerShape(32.dp)
    val labelColor = Color(0xFFE1EBCD)
    Box(modifier.fillMaxWidth().heightIn(min=64.dp).clip(shape).background(Color(0xFF232B20))
        .then(if (focused && active) Modifier.border(2.dp, labelColor, shape) else Modifier)
        .onSizeChanged { width=it.width.toFloat() }
        .onFocusChanged { focused = it.isFocused }
        .onKeyEvent { event ->
            val key = event.key
            if (active && (key == Key.Enter || key == Key.Spacebar || key == Key.DirectionCenter)) {
                if (event.type == KeyEventType.KeyUp) latestConfirm()
                true
            } else false
        }.focusable(enabled = active)
        .semantics(mergeDescendants=true) {
            contentDescription = if(busy) "Preparing pack for WhatsApp" else "Slide to add to WhatsApp"
            if(!active) disabled()
            customActions = if(active) listOf(CustomAccessibilityAction("Confirm add to WhatsApp") { latestConfirm(); true }) else emptyList()
        }.pointerInput(active,travel,rtl) {
            if(active) detectHorizontalDragGestures(
                onDragStart={ position=0f; tick=0; dragging=true; com.stikr.app.audio.AppSounds.slide() },
                onHorizontalDrag={ change, amount ->
                    change.consume()
                    position = (position + if (rtl) -amount else amount).coerceIn(0f, travel)
                    val next = if(travel>0) (position/travel*6).toInt() else 0
                    if(next!=tick) { tick=next; view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK) }
                },
                onDragCancel={ position=0f; dragging=false },
                onDragEnd={ val confirmed=slideConfirmed(position,travel); position=0f; dragging=false; if(confirmed) latestConfirm() },
            )
        }, contentAlignment=Alignment.Center) {
        // Pure drawing beneath the content: never adds a second input or semantics layer.
        Canvas(Modifier.matchParentSize().graphicsLayer { scaleX = if (rtl) -1f else 1f }) {
            if (active && position > 0f && travel > 0f) {
                val progress = (position / travel).coerceIn(0f, 1f)
                val front = (inset + position + knob * .55f).coerceAtMost(size.width)
                val amplitude = if (reducedMotion) 0f else 12.dp.toPx() * sin(progress * PI).toFloat()
                val liquid = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(front, 0f)
                    cubicTo(front - amplitude, size.height * .22f,
                        front + amplitude, size.height * .34f, front + amplitude * .4f, size.height * .5f)
                    cubicTo(front - amplitude, size.height * .67f,
                        front + amplitude, size.height * .85f, front, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(liquid, Brush.horizontalGradient(listOf(Color(0xFF3D5137), Color(0xFF87B2A3))))
                if (!reducedMotion) {
                    repeat(3) { line ->
                        val wave = Path()
                        repeat(36) { index ->
                            val x = front * index / 35f
                            val y = size.height * (.22f + line*.26f) + sin(x*.036f-phase+line)*4.dp.toPx()
                            if(index==0) wave.moveTo(x,y) else wave.lineTo(x,y)
                        }
                        drawPath(wave,Color(0xFFCCECD9).copy(alpha=.18f),style=Stroke(1.dp.toPx()))
                    }
                    repeat(3) { index ->
                        val radius = (2f + index) * density * sin(progress * PI).toFloat()
                        drawCircle(Color(0xFFA9BD83).copy(alpha = .18f + progress * .16f),
                            radius, Offset(front + (12f + index * 9f) * density,
                                size.height * (.25f + index * .24f)))
                    }
                }
            }
        }
        val progress = if (travel>0) (position/travel).coerceIn(0f,1f) else 0f
        val front = if(position>0) (inset+position+knob*.55f).coerceAtMost(width) else 0f
        Box(Modifier.fillMaxWidth().clearAndSetSemantics {}, contentAlignment=Alignment.Center) {
            val label = if (busy) "Preparing pack…" else "Slide to add to WhatsApp"
            for (submerged in listOf(false, true)) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = labelColor.copy(alpha = if (submerged) .4f else if (active || busy) 1f else .65f),
                    modifier = Modifier.fillMaxWidth().drawWithContent {
                        val edge = if (rtl) size.width - front else front
                        val left = if (submerged == rtl) edge else 0f
                        val right = if (submerged == rtl) size.width else edge
                        clipRect(left = left, right = right) { this@drawWithContent.drawContent() }
                    }.blur(if (submerged && !reducedMotion) .5.dp else 0.dp)
                        .padding(horizontal = 60.dp, vertical = 12.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        WhatsAppMark(Modifier.align(Alignment.CenterEnd).padding(end=17.dp).size(24.dp))
        Box(Modifier.align(Alignment.CenterStart).offset { IntOffset((inset+position).roundToInt(),0) }.size(52.dp).graphicsLayer { scaleX=1f+.18f*progress; scaleY=scaleX }.background(if(active) Color(0xFFBCC99B) else Color(0xFF646C5B),RoundedCornerShape(26.dp)),contentAlignment=Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward,null,tint=Color(0xFF263113))
        }
    }
}

/** Call only after WhatsApp returns Activity.RESULT_OK. */
@Composable
fun PackAddedCelebration(pack: StickerPack, onFinished: () -> Unit) {
    val context = LocalContext.current
    val reduced = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val arrival = remember(pack.id) { Animatable(if (reduced) 1f else 0f) }
    val confirmation = remember(pack.id) { Animatable(if (reduced) 1f else 0f) }
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(pack.id) {
        if (!reduced) {
            arrival.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
            confirmation.animateTo(1f, tween(200))
        }
        delay(1600)
        finish()
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color(0xED0C0E0D)).safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        // Bound both axes: the collectible must leave room for the outcome on short phones.
        val cardWidth = minOf(252.dp, maxWidth * .66f, (maxHeight - 180.dp).coerceAtLeast(0.dp) / 1.95f)
        val travel = with(LocalDensity.current) { maxHeight.toPx() }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 20.dp),
        ) {
            Text(
                "Pack added", style = MaterialTheme.typography.headlineMedium,
                color = Color(0xFFF3F7E9),
                modifier = Modifier.padding(bottom = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
            Box(Modifier.width(cardWidth).graphicsLayer {
                // A bottom-hinged reveal, rather than a full sideways turntable spin.
                transformOrigin = TransformOrigin(.5f, 1f)
                rotationX = -78f * (1f - arrival.value)
                translationY = travel * (1f - arrival.value)
                alpha = arrival.value
                cameraDistance = 16f * density
            }) {
                PackCollectionCard(pack)
            }
            Row(
                Modifier.padding(top = 24.dp).graphicsLayer { alpha = confirmation.value },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier.size(36.dp).background(Color(0xFFD3EF76), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Check, null, Modifier.size(23.dp), tint = Color(0xFF263113))
                }
                Text("Added to WhatsApp", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE1EBCD))
            }
        }
    }
}
