package com.stikr.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import com.stikr.app.ui.neo.rememberPressProgress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import com.stikr.app.ui.neo.NeoHaptic
import com.stikr.app.ui.neo.rememberHaptics
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stikr.app.R
import com.stikr.app.data.StickerPack
import com.stikr.app.ui.neo.Neo
import com.stikr.app.ui.neo.neoGlass
import com.stikr.app.ui.theme.NeoDimens
import com.stikr.app.ui.theme.NeoShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomePackCard(
    pack: StickerPack,
    modifier: Modifier = Modifier,
    pinned: Boolean = false,
    onOpen: () -> Unit,
    onActions: (() -> Unit)? = null,
    coverModifier: Modifier = Modifier,
) {
    val palette = Neo.palette
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    val press = rememberPressProgress(interaction)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                role = Role.Button,
                onClickLabel = "Open pack",
                onClick = { haptics(NeoHaptic.Tap); onOpen() },
                onLongClickLabel = if (onActions != null) "Pack actions" else null,
                onLongClick = onActions,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .graphicsLayer {
                    scaleX = 1f - press.value * .035f
                    scaleY = scaleX
                    rotationZ = -.8f * press.value
                }
                .clip(RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.matchParentSize().background(Color(0xFF0D1413)))
            Box(coverModifier.fillMaxSize(.87f), contentAlignment = Alignment.Center) {
                HomePackCover(pack, pinned)
                DiscFinish(Modifier.matchParentSize(), pressProgress = { press.value })
            }
            Image(
                painterResource(R.drawable.home_jewel_case),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.FillBounds,
                alpha = .88f,
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = pinned,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                enter = scaleIn(
                    initialScale = .72f,
                    animationSpec = spring(dampingRatio = .62f, stiffness = Spring.StiffnessMedium),
                ) + fadeIn(),
                exit = scaleOut(targetScale = .78f) + fadeOut(),
            ) {
                Text(
                    text = "Pinned",
                    modifier = Modifier
                        .background(palette.butter, NeoShapes.tag)
                        .drawWithCache {
                            val fold = 7.dp.toPx()
                            val corner = Path().apply {
                                moveTo(size.width - fold, 0f)
                                lineTo(size.width, fold)
                                lineTo(size.width - fold, fold)
                                close()
                            }
                            onDrawWithContent {
                                drawContent()
                                drawPath(corner, palette.onAccent.copy(alpha = .28f))
                            }
                        }
                        .padding(start = 6.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
                    color = palette.onAccent,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = NeoDimens.touch),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(start = 2.dp, end = 4.dp, top = 6.dp, bottom = 5.dp)) {
                Text(
                    text = pack.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val count = pack.stickerCount
                Text(
                    text = if (count == 1) "1 sticker" else "$count stickers",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
            if (onActions != null) {
                IconButton(onClick = onActions, modifier = Modifier.size(NeoDimens.touch)) {
                    Box(
                        Modifier.size(33.dp).neoGlass(Color(0xFF46594F), CircleShape, opacity = .55f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "Actions for ${pack.name}",
                            tint = palette.ink,
                            modifier = Modifier.size(18.dp).rotate(90f),
                        )
                    }
                }
            }
        }
    }
}

/** Optical highlights and a hub sit above each pack's own cover. */
@Composable
private fun DiscFinish(modifier: Modifier, pressProgress: () -> Float = { 0f }) {
    Canvas(modifier) {
        scale(size.width / 100f, size.height / 100f, pivot = Offset.Zero) {
            val shift = pressProgress() * 14f
            val shine = Color(0xFFF6FFFE)
            val hub = Offset(50f, 50f)
            val sheen = Brush.linearGradient(
                0f to Color.Transparent,
                .35f to shine.copy(alpha = .20f + pressProgress() * .10f),
                .47f to Color.Transparent,
                .7f to Color.Transparent,
                .85f to Color(0x5077CDBA),
                1f to Color.Transparent,
                start = Offset(8f + shift, 3f + shift * .5f),
                end = Offset(92f + shift, 96f + shift * .5f),
            )
            drawCircle(sheen, radius = 49f, center = hub)
            drawCircle(shine.copy(alpha = .66f), radius = 49f, center = hub, style = Stroke(.6f))
            drawCircle(shine.copy(alpha = .28f), radius = 46.5f, center = hub, style = Stroke(.45f))
            drawCircle(shine.copy(alpha = .20f), radius = 43.5f, center = hub, style = Stroke(.3f))
            drawCircle(Color(0xFF152422), radius = 8f, center = hub)
            drawCircle(shine.copy(alpha = .71f), radius = 8.7f, center = hub, style = Stroke(.7f))
            drawCircle(shine.copy(alpha = .34f), radius = 10.5f, center = hub, style = Stroke(.5f))
            drawCircle(shine.copy(alpha = .30f), radius = 5.5f, center = hub, style = Stroke(.45f))
        }
    }
}

@Composable
private fun HomePackCover(pack: StickerPack, pinned: Boolean) {
    val directory = File(LocalContext.current.filesDir, "packs/${pack.id}")
    val thumbnail = pack.thumbnailImage
    val firstSticker = pack.stickers.firstOrNull()
    // Replacing a custom thumbnail or a sticker can keep its filename.
    val image by key(directory, thumbnail, firstSticker, pack.contentVersion, pinned) {
        produceState<PackArtwork?>(initialValue = null) {
            value = withContext(Dispatchers.IO) {
                sequenceOf(thumbnail, firstSticker)
                    .filterNotNull()
                    .map { name -> File(name).let { if (it.isAbsolute) it else File(directory, name) } }
                    .firstNotNullOfOrNull { file ->
                        decodeHomePackCover(file)?.let { bitmap ->
                            PackArtwork(bitmap.asImageBitmap(), if (pinned) artworkTint(bitmap) else Color.Transparent)
                        }
                    }
            }
        }
    }

    val artwork = image
    val disc = Modifier.fillMaxSize().clip(CircleShape)
        .background(Brush.linearGradient(listOf(Color(0xFF52645E), Color(0xFF152321), Color(0xFF344843))))
    if (artwork == null) {
        Box(disc, contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.stikr_ghost), null, Modifier.fillMaxSize(.75f).clip(CircleShape))
        }
    } else {
        Image(
            bitmap = artwork.image,
            contentDescription = null,
            modifier = disc.background(artwork.tint),
            contentScale = ContentScale.Crop,
        )
    }
}

private data class PackArtwork(val image: ImageBitmap, val tint: Color)

private fun artworkTint(bitmap: Bitmap): Color {
    var red = 0
    var green = 0
    var blue = 0
    var samples = 0
    for (row in 1..7) {
        for (column in 1..7) {
            val pixel = bitmap.getPixel(bitmap.width * column / 8, bitmap.height * row / 8)
            if (android.graphics.Color.alpha(pixel) < 128) continue
            red += android.graphics.Color.red(pixel)
            green += android.graphics.Color.green(pixel)
            blue += android.graphics.Color.blue(pixel)
            samples++
        }
    }
    if (samples == 0) return Color.Transparent
    return Color(red / samples, green / samples, blue / samples).copy(alpha = .24f)
}

private fun decodeHomePackCover(file: File): Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, options)
    val longestSide = maxOf(options.outWidth, options.outHeight)
    if (longestSide <= 0) return null

    options.inJustDecodeBounds = false
    options.inSampleSize = (longestSide / 384).coerceAtLeast(1).takeHighestOneBit()
    return BitmapFactory.decodeFile(file.path, options)
}
