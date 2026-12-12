package com.stikr.app.ui

import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.stikr.app.render.StickerRenderer.Style
import com.stikr.app.ui.neo.*
import kotlin.math.*

internal fun Style.textLayer(index: Int): Style = if (index == 0) copy(extraCaptions = emptyList()) else extraCaptions.getOrNull(index - 1) ?: copy(extraCaptions = emptyList())
internal fun Style.withTextLayer(index: Int, layer: Style): Style = if (index == 0) layer.copy(extraCaptions = extraCaptions)
    else copy(extraCaptions = extraCaptions.toMutableList().apply { if (index - 1 in indices) this[index - 1] = layer.copy(extraCaptions = emptyList()) })

/** Centroid-relative transforms keep the text under the two fingers while rotating/scaling. */
@Composable
internal fun Modifier.stickerTextGestures(style: Style, selected: Int, enabled: Boolean, onStyle: (Style) -> Unit): Modifier {
    val current by rememberUpdatedState(style)
    val change by rememberUpdatedState(onStyle)
    return if (!enabled) this else pointerInput(selected) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed=false)
            var working = current
            var preciseSize = working.textLayer(selected).captionSize.toFloat()
            var pastSlop = false
            var totalZoom = 1f
            var totalRotation = 0f
            var totalPan = Offset.Zero
            do {
                val event = awaitPointerEvent()
                val cancelled = event.changes.any { it.isConsumed }
                if (!cancelled) {
                    val zoom=event.calculateZoom()
                    val rotation=event.calculateRotation()
                    val pan=event.calculatePan()
                    if (!pastSlop) {
                        totalZoom*=zoom; totalRotation+=rotation; totalPan+=pan
                        val radius=event.calculateCentroidSize(useCurrent=false)
                        pastSlop=abs(1-totalZoom)*radius>viewConfiguration.touchSlop || abs(totalRotation)*PI.toFloat()/180f*radius>viewConfiguration.touchSlop || totalPan.getDistance()>viewConfiguration.touchSlop
                    }
                    if (pastSlop && (zoom != 1f || rotation != 0f || pan != Offset.Zero)) {
                        val layer=working.textLayer(selected)
                        if(layer.caption.isNotBlank()) {
                            val centroid=event.calculateCentroid(useCurrent=false)
                            val oldSize=layer.captionSize.coerceAtLeast(8)
                            preciseSize=(preciseSize*zoom).coerceIn(8f,320f)
                            val newSize=preciseSize.roundToInt()
                            val scale=newSize.toFloat()/oldSize
                            val oldX=(layer.captionX?:.5f)*size.width
                            val oldY=(layer.captionY?:if(layer.captionPosition==com.stikr.app.render.StickerRenderer.CaptionPosition.TOP) .12f else .88f)*size.height
                            val v=Offset(oldX-centroid.x,oldY-centroid.y)*scale
                            val radians=rotation*PI.toFloat()/180f
                            val point=Offset(v.x*cos(radians)-v.y*sin(radians),v.x*sin(radians)+v.y*cos(radians))+centroid+pan
                            working=working.withTextLayer(selected,layer.copy(captionX=(point.x/size.width).coerceIn(0f,1f),captionY=(point.y/size.height).coerceIn(0f,1f),captionSize=newSize,captionRotation=layer.captionRotation+rotation))
                            change(working)
                            event.changes.forEach { if(it.pressed) it.consume() }
                        }
                    }
                }
            } while (!cancelled && event.changes.any { it.pressed })
        }
    }
}

@Composable
internal fun StickerTextPanel(
    style: Style,
    enabled: Boolean,
    selected: Int,
    onSelected: (Int) -> Unit,
    onStyle: (Style) -> Unit,
    recentCaptions: List<String> = emptyList(),
    onPickCaption: (String) -> Unit = {},
) {
    val layer = style.textLayer(selected)
    val change: (Style) -> Unit = { onStyle(style.withTextLayer(selected, it)) }
    val palette = Neo.palette
    NeoCard(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp)) {
        Text("Your text", style = MaterialTheme.typography.titleLarge, color = palette.ink)
        Spacer(Modifier.height(12.dp))
        val compactPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeoOutlinedButton("Add text", {
                if (style.caption.isBlank() && style.extraCaptions.isEmpty()) {
                    onStyle(style.copy(caption="Your text",captionX=.5f,captionY=.5f,captionFont="condensed",captionSize=60));onSelected(0)
                } else if (style.extraCaptions.size < 19) {
                    onStyle(style.copy(extraCaptions=style.extraCaptions + Style(caption="Your text",captionX=.5f,captionY=.5f,captionFont="condensed",captionSize=60)))
                    onSelected(style.extraCaptions.size+1)
                }
            }, enabled=enabled && style.extraCaptions.size<19, modifier=Modifier.weight(1f).fillMaxHeight(), contentPadding=compactPadding)
            NeoOutlinedButton("Duplicate", {
                onStyle(style.copy(extraCaptions=style.extraCaptions + layer.copy(captionY=((layer.captionY?:.5f)+.05f).coerceAtMost(1f))))
                onSelected(style.extraCaptions.size+1)
            }, enabled=enabled && layer.caption.isNotBlank() && style.extraCaptions.size<19, modifier=Modifier.weight(1f).fillMaxHeight(), contentPadding=compactPadding)
        }
        if (style.extraCaptions.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Text layers", style = MaterialTheme.typography.labelLarge, color = palette.muted)
            Spacer(Modifier.height(6.dp))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 384.dp * LocalDensity.current.fontScale) 4 else 2
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..style.extraCaptions.size).chunked(columns).forEach { indices ->
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            indices.forEach { index ->
                                val caption = style.textLayer(index).caption.trim()
                                val firstLine = caption.lineSequence().first()
                                val visibleLength = Character.codePointCount(firstLine, 0, firstLine.length)
                                val preview = when {
                                    visibleLength > 16 -> {
                                        val end = Character.offsetByCodePoints(firstLine, 0, 16)
                                        firstLine.substring(0, end) + "…"
                                    }
                                    firstLine.isBlank() -> "Empty layer"
                                    else -> firstLine
                                }
                                NeoButton(
                                    text = preview,
                                    onClick = { onSelected(index) },
                                    modifier = Modifier.weight(1f).fillMaxHeight().semantics {
                                        this.selected = index == selected
                                        contentDescription = "Text layer ${index + 1}, $preview"
                                    },
                                    fill = if (index == selected) palette.cherry else palette.card,
                                    enabled = enabled,
                                    contentPadding = compactPadding,
                                )
                            }
                            repeat(columns - indices.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        NeoTextField(layer.caption, { value -> change(layer.copy(caption=value.take(500),captionX=layer.captionX?:.5f,captionY=layer.captionY?:.78f)) }, label="Your text", placeholder="Say something", enabled=enabled, singleLine=false)
        if (recentCaptions.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("RECENT", style=MaterialTheme.typography.labelMedium, color=palette.muted)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                recentCaptions.forEach { caption ->
                    NeoTextButton(caption, { onPickCaption(caption) }, enabled = enabled)
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("Text editing", style=MaterialTheme.typography.titleMedium,color=palette.ink)
        Spacer(Modifier.height(14.dp))
        TextStyleControls(layer.captionFont,layer.captionSize,layer.captionBold,layer.captionBackground,layer.captionTextColor?:layer.captionColor.fill,
            { change(layer.copy(captionFont=it)) },{ change(layer.copy(captionSize=it,captionX=layer.captionX?:.5f,captionY=layer.captionY?:.78f)) },
            { change(layer.copy(captionBold=it)) },{ change(layer.copy(captionBackground=it)) },{ change(layer.copy(captionTextColor=it)) },8f..320f, enabled = enabled)
        Spacer(Modifier.height(16.dp))
        listOf("Italic" to layer.captionItalic,"Underline" to layer.captionUnderline,"Strikethrough" to layer.captionStrike).forEachIndexed { index, item ->
            Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                Text(item.first,Modifier.weight(1f),color=palette.ink)
                NeoSwitch(item.second,{ checked -> change(when(index){0->layer.copy(captionItalic=checked);1->layer.copy(captionUnderline=checked);else->layer.copy(captionStrike=checked)}) },enabled=enabled,contentDescription=item.first+" text")
            }
        }
        CustomTextColor("Custom text colour",layer.captionTextColor?:layer.captionColor.fill,enabled) { change(layer.copy(captionTextColor=it)) }
        CustomTextColor("Custom background colour",layer.captionBackground,enabled) { change(layer.copy(captionBackground=it)) }
        Spacer(Modifier.height(16.dp))
        Text("Alignment",color=palette.muted)
        NeoSegmented(listOf("Left","Centre","Right"),listOf("left","center","right").indexOf(layer.captionAlign).coerceAtLeast(0),{ change(layer.copy(captionAlign=listOf("left","center","right")[it])) },enabled=enabled)
        Spacer(Modifier.height(16.dp))
        val angle = ((layer.captionRotation + 180f) % 360f + 360f) % 360f - 180f
        Text("Rotation · ${angle.roundToInt()}°",color=palette.ink)
        NeoSlider(angle,{change(layer.copy(captionRotation=it))},-180f..180f,"Text rotation",enabled=enabled)
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeoOutlinedButton(
                "Turn left 90°",
                { change(layer.copy(captionRotation = angle - 90f)) },
                enabled = enabled && layer.caption.isNotBlank(),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentPadding = compactPadding,
            )
            NeoOutlinedButton(
                "Turn right 90°",
                { change(layer.copy(captionRotation = angle + 90f)) },
                enabled = enabled && layer.caption.isNotBlank(),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentPadding = compactPadding,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            NeoOutlinedButton("Re-centre",{change(layer.copy(captionX=.5f,captionY=.5f))},modifier=Modifier.weight(1f).fillMaxHeight(),enabled=enabled,contentPadding=compactPadding)
            NeoOutlinedButton("Reset rotation",{change(layer.copy(captionRotation=0f))},modifier=Modifier.weight(1f).fillMaxHeight(),enabled=enabled,contentPadding=compactPadding)
        }
        Spacer(Modifier.height(10.dp))
        NeoOutlinedButton("Fit text to canvas", {
            val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                typeface=com.stikr.app.render.StickerTypography.typeface(layer.captionFont,layer.captionBold,layer.captionItalic)
                textSize=layer.captionSize.toFloat()
            }
            val lines=layer.caption.split('\n')
            val w=lines.maxOfOrNull { paint.measureText(it) } ?: 1f
            val h=(paint.fontMetrics.descent-paint.fontMetrics.ascent)*1.1f*lines.size
            val angle=layer.captionRotation*PI.toFloat()/180f
            val width=abs(w*cos(angle))+abs(h*sin(angle))+paint.textSize*.36f
            val height=abs(w*sin(angle))+abs(h*cos(angle))+paint.textSize*.24f
            val size=(layer.captionSize*min(448f/width.coerceAtLeast(1f),448f/height.coerceAtLeast(1f))).roundToInt().coerceIn(8,320)
            change(layer.copy(captionSize=size,captionX=.5f,captionY=.5f))
        },enabled=enabled)
        Spacer(Modifier.height(10.dp))
        NeoOutlinedButton("Delete text",{
            if(selected==0) {
                val next=style.extraCaptions.firstOrNull()
                onStyle(if(next==null) style.copy(caption="") else next.copy(outline=style.outline,outlineColor=style.outlineColor,roundedCorners=style.roundedCorners,extraCaptions=style.extraCaptions.drop(1)))
                onSelected(0)
            }
            else {onStyle(style.copy(extraCaptions=style.extraCaptions.filterIndexed { i,_->i!=selected-1 }));onSelected(0)}
        },enabled=enabled)
        Spacer(Modifier.height(12.dp))
        Text("Drag on the canvas to move the selected text. Pinch to resize; twist with two fingers to rotate freely.",style=MaterialTheme.typography.bodySmall,color=palette.muted)
    }
}

@Composable
private fun CustomTextColor(label:String, color:Int, enabled: Boolean, onColor:(Int)->Unit) {
    var value by remember(color) { mutableStateOf("#"+String.format("%06X", color and 0xFFFFFF)) }
    NeoTextField(value,{ text -> value=text.take(7); if(text.matches(Regex("#[0-9a-fA-F]{6}"))) onColor(android.graphics.Color.parseColor(text)) },label=label,placeholder="#RRGGBB",enabled=enabled)
}
