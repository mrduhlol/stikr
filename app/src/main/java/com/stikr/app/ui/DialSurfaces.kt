package com.stikr.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stikr.app.R
import com.stikr.app.data.StickerPack
import java.io.File
import kotlinx.coroutines.launch
import kotlin.math.*

internal val DialCharcoal = Color(0xFF171715)
internal val DialCream = Color(0xFFF2EADF)
internal val DialLime = Color(0xFFD9F479)
private val DialInk = Color(0xFF24221E)
private const val Detent = 30f

internal fun dialAngle(point: Offset, pivot: Offset): Float =
    atan2(point.x - pivot.x, pivot.y - point.y) * (180f / PI.toFloat())

internal fun dialDelta(previous: Float, current: Float): Float =
    (current - previous + 540f) % 360f - 180f

internal fun dialLanding(position: Float, speed: Float, count: Int): Int =
    (position + (speed * 95f).coerceIn(-1.25f, 1.25f)).roundToInt().coerceIn(0, count - 1)

@Composable
internal fun DialPlate(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.sizeIn(maxWidth = 340.dp).aspectRatio(1f).shadow(7.dp, CircleShape)
            .background(
                Brush.radialGradient(
                    0f to DialCream, .76f to DialCream, .93f to Color(0xFFD3C7B6),
                    1f to Color(0xFFFFF7EB),
                ),
                CircleShape,
            )
            .border(2.dp, Color(0xFFFFF8EC), CircleShape),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

private fun StickerPack.dialFile(root: File): File? =
    (thumbnailImage ?: stickers.firstOrNull() ?: trayImage)?.let { root.resolve(id).resolve(it) }

@Composable
internal fun PackDial(
    packs: List<StickerPack>,
    root: File,
    onOpen: (String) -> Unit,
    onOptions: ((String) -> Unit)?,
    pinnedId: String?,
    coverModifier: (String) -> Modifier,
) {
    var selectedId by rememberSaveable { mutableStateOf(packs.first().id) }
    val index = packs.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    var dragging by remember { mutableStateOf(false) }
    var gestureEnd by remember { mutableIntStateOf(0) }
    var position by remember { mutableFloatStateOf(index.toFloat()) }
    LaunchedEffect(dragging, index, gestureEnd) {
        if (!dragging) {
            Animatable(position).animateTo(index.toFloat(), spring(dampingRatio = .88f)) { position = value }
        }
    }
    val shown = position
    val pack = packs[index]
    val view = LocalView.current
    val currentPacks by rememberUpdatedState(packs)
    var showList by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(DialCharcoal).padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        DialPlate(coverModifier(pack.id).fillMaxWidth(.86f).clickable(role = Role.Button, onClickLabel = "Open pack") { onOpen(pack.id) }) {
            Crossfade(pack.dialFile(root), label = "Pack preview", modifier = Modifier.fillMaxSize(.76f)) { file ->
                if (file != null) StickerImage(file, null, Modifier.fillMaxSize(), pack.contentVersion)
                else Image(painterResource(R.drawable.stikr_ghost), null, Modifier.fillMaxSize(.5f))
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("%02d".format(index + 1), color = DialCream, style = MaterialTheme.typography.displaySmall)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(pack.name, color = DialCream, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(role = Role.Button) { onOpen(pack.id) }.heightIn(min = 48.dp),
                    style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${index + 1} / ${packs.size}  ·  Static", color = DialLime)
            }
            if (pack.id == pinnedId) Text("Pinned", color = DialLime)
            if (onOptions != null) TextButton(
                onClick = { onOptions(pack.id) },
                modifier = Modifier.semantics { contentDescription = "Actions for ${pack.name}" },
            ) { Text("Options", color = DialCream) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(enabled = index > 0, onClick = { selectedId = packs[index - 1].id }) { Text("Previous") }
            Box {
                TextButton(onClick = { showList = true }) { Text("All packs") }
                DropdownMenu(expanded = showList, onDismissRequest = { showList = false }) {
                    packs.forEach { entry ->
                        DropdownMenuItem(text = { Text(entry.name) }, onClick = {
                            selectedId = entry.id
                            showList = false
                        })
                    }
                }
            }
            TextButton(enabled = index < packs.lastIndex, onClick = { selectedId = packs[index + 1].id }) { Text("Next") }
        }
        Box(
            Modifier.fillMaxWidth().height(218.dp).clipToBounds()
                .pointerInput(packs.map { it.id }) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pivot = Offset(size.width / 2f, size.height * 1.10f)
                        var previous = dialAngle(down.position, pivot)
                        var velocity = 0f
                        var timestamp = down.uptimeMillis
                        var started = false
                        var cancelled = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pointer = event.changes.firstOrNull { it.id == down.id }
                                if (pointer == null || pointer.isConsumed || event.changes.any { it.id != down.id && it.pressed }) {
                                    cancelled = true
                                    break
                                }
                                if (!pointer.pressed) {
                                    if (pointer.uptimeMillis - timestamp > 85) velocity = 0f
                                    break
                                }
                                val angle = dialAngle(pointer.position, pivot)
                                if (!started && (pointer.position - down.position).getDistance() < viewConfiguration.touchSlop) continue
                                if (!started) {
                                    started = true
                                    dragging = true
                                }
                                val delta = -dialDelta(previous, angle) / Detent
                                val last = position.roundToInt()
                                position = (position + delta).coerceIn(0f, (currentPacks.size - 1).toFloat())
                                if (last != position.roundToInt()) view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                velocity = velocity * .55f + delta / (pointer.uptimeMillis - timestamp).coerceAtLeast(1) * .45f
                                timestamp = pointer.uptimeMillis
                                previous = angle
                                pointer.consume()
                            }
                            if (started && !cancelled) selectedId = currentPacks[dialLanding(position, velocity, currentPacks.size)].id
                        } finally {
                            if (started) {
                                dragging = false
                                gestureEnd++
                            }
                        }
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2, size.height * 1.10f)
                val radius = min(size.width * .64f, size.height * .99f)
                drawCircle(DialCream, radius, center)
                val nearest = shown.roundToInt()
                val rim = Offset(center.x - radius, center.y - radius)
                for (item in (nearest - 3).coerceAtLeast(0)..(nearest + 3).coerceAtMost(packs.lastIndex)) {
                    val start = -90f + (item - shown) * Detent - Detent / 2f
                    drawArc(if (item == nearest) DialLime else Color(0xFFE7DDCF),
                        start + .65f, Detent - 1.3f, true, rim, Size(radius * 2, radius * 2))
                }
                drawCircle(Color(0xFFF8F0E4), radius * .51f, center)
                drawCircle(DialInk, radius * .47f, center)
                for (tick in -15..15) {
                    val angle = (tick * 6f - 90f - (shown % 1f) * Detent) * PI / 180
                    val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                    drawLine(DialCream.copy(alpha = .55f), center + direction * (radius * .39f),
                        center + direction * (radius * .45f), 1.dp.toPx())
                }
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val radius = minOf(maxWidth * .64f, maxHeight * .99f)
                val nearest = shown.roundToInt()
                for (item in (nearest - 2).coerceAtLeast(0)..(nearest + 2).coerceAtMost(packs.lastIndex)) {
                    val angle = (item - shown) * Detent * PI / 180
                    val entry = packs[item]
                    Column(
                        Modifier.absoluteOffset(maxWidth / 2 - 33.dp + radius * (.72f * sin(angle).toFloat()),
                            maxHeight * 1.10f - radius * (.72f * cos(angle).toFloat()) - 35.dp)
                            .width(66.dp).heightIn(min = 48.dp)
                            .semantics { contentDescription = "Pack ${item + 1}, ${entry.name}" }
                            .clickable(role = Role.Button) {
                                if (item == index) onOpen(entry.id) else selectedId = entry.id
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        StickerImage(entry.dialFile(root), null, Modifier.size(46.dp), entry.contentVersion)
                        Text("%02d".format(item + 1), color = DialInk, fontWeight = FontWeight.Bold)
                        Text(entry.name, color = DialInk, modifier = Modifier.clearAndSetSemantics {}, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
internal fun StickerReel(
    pack: StickerPack,
    directory: File,
    onOpen: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onRemove: (String) -> Unit,
    coverModifier: Modifier,
) {
    val pager = rememberPagerState { pack.stickers.size }
    val scope = rememberCoroutineScope()
    val index = pager.currentPage.coerceIn(0, pack.stickers.lastIndex)
    val sticker = pack.stickers[index]
    fun goTo(page: Int) {
        scope.launch { pager.animateScrollToPage(page) }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        DialPlate(coverModifier.fillMaxWidth(.85f).semantics { contentDescription = "Sticker ${index + 1}" }.clickable(role = Role.Button, onClickLabel = "Sticker actions") { onOpen(sticker) }) {
            Crossfade(sticker, label = "Sticker preview", modifier = Modifier.fillMaxSize(.77f)) { name ->
                StickerImage(directory.resolve(name), null, Modifier.fillMaxSize(), pack.contentVersion)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(enabled = index > 0, onClick = { goTo(index - 1) }) { Text("Previous") }
            Text("${index + 1} / ${pack.stickers.size}  ·  Static", color = DialCream)
            TextButton(enabled = index < pack.stickers.lastIndex, onClick = { goTo(index + 1) }) { Text("Next") }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            HorizontalPager(
                state = pager,
                key = { pack.stickers[it] },
                pageSize = androidx.compose.foundation.pager.PageSize.Fixed(76.dp),
                contentPadding = PaddingValues(horizontal = ((maxWidth - 92.dp) / 2).coerceAtLeast(0.dp)),
                pageSpacing = 6.dp,
                modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF48453E), RoundedCornerShape(22.dp)).padding(8.dp),
            ) { page ->
                val name = pack.stickers[page]
                val shape = RoundedCornerShape(16.dp)
                Box(
                    Modifier.size(76.dp).graphicsLayer {
                        val distance = abs(page - pager.currentPage - pager.currentPageOffsetFraction).coerceIn(0f, 2f)
                        scaleX = 1f - distance * .08f
                        scaleY = scaleX
                        alpha = 1f - distance * .12f
                    }.border(2.dp, if (index == page) DialLime else Color.Transparent, shape)
                        .clickable(role = Role.Button, onClickLabel = "Select sticker ${page + 1}") {
                            if (page == index) onOpen(name) else goTo(page)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    StickerImage(directory.resolve(name), null, Modifier.size(62.dp), pack.contentVersion)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = { onEdit(sticker) }) { Text("Edit") }
            TextButton(onClick = { onDuplicate(sticker) }) { Text("Duplicate") }
            TextButton(onClick = { onRemove(sticker) }) { Text("Remove") }
        }
    }
}
