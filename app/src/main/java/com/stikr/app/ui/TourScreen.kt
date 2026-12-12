package com.stikr.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.stikr.app.R
import com.stikr.app.data.StickerPack
import com.stikr.app.ui.neo.Neo
import com.stikr.app.ui.neo.NeoButton

/** Full-screen first-run composition. Skip and finish share the persisted completion callback. */
@Composable
fun TourOverlay(onDone: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(0) }
    val p = Neo.palette
    val titles = listOf("Make stickers from photos", "Give your pack a look", "Send your pack to WhatsApp")
    val bodies = listOf(
        "Pick the photos that say it best. Make one sticker or a whole pack.",
        "Set an outline or caption for the whole pack, then fine-tune individual stickers.",
        "Slide to add your pack to WhatsApp. You can also save a local backup.",
    )
    BackHandler { }
    Box(
        Modifier.fillMaxSize().collectionBackground().safeDrawingPadding().padding(horizontal = 20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxSize().padding(vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.stikr_ghost), "stikr", Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
                Spacer(Modifier.weight(1f))
                Text(
                    "${(page + 1).toString().padStart(2, '0')} / ${titles.size.toString().padStart(2, '0')}",
                    style = MaterialTheme.typography.labelMedium,
                    color = p.muted,
                    modifier = Modifier.semantics {
                        contentDescription = "Step ${page + 1} of ${titles.size}"
                        liveRegion = LiveRegionMode.Polite
                    },
                )
            }
            key(page) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(top = 20.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        titles[page],
                        style = MaterialTheme.typography.headlineLarge,
                        color = p.ink,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        bodies[page],
                        style = MaterialTheme.typography.bodyLarge,
                        color = p.muted,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    TourArtwork(
                        page,
                        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 12.dp)
                            .clearAndSetSemantics { },
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    onClick = { if (page > 0) page-- else onDone() },
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text(if (page > 0) "Back" else "Skip", color = p.muted)
                }
                NeoButton(
                    text = if (page == titles.lastIndex) "Get started" else "Continue",
                    onClick = { if (page == titles.lastIndex) onDone() else page++ },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                )
            }
        }
    }
}

/** The same collectible card and supplied reaction photos used in the collection. */
@Composable
private fun TourArtwork(page: Int, modifier: Modifier) {
    val p = Neo.palette
    val photos = listOf(R.drawable.tour_reaction_ha, R.drawable.tour_reaction_grin, R.drawable.tour_reaction_shock,
        R.drawable.tour_reaction_joker, R.drawable.tour_reaction_doge, R.drawable.tour_reaction_wallet)
    Box(modifier, contentAlignment = Alignment.Center) {
        when (page) {
            0 -> PackCollectionCard(
                StickerPack(
                    "tour", "Reactions", "Abhishek", 1793491200000,
                    (1..10).map { "$it.webp" }, serialNumber = 1, displayId = "86483904",
                ),
                Modifier.width(166.dp).rotate(-6f),
                coverResource = R.drawable.tour_preview_cover,
            )
            1 -> Column(
                Modifier.widthIn(max = 248.dp).fillMaxWidth().rotate(-5f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                photos.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { image ->
                            Image(painterResource(image), null, Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                                .background(p.card).padding(6.dp), contentScale=ContentScale.Fit)
                        }
                    }
                }
            }
            else -> Column(
                Modifier.widthIn(max = 340.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("you know exactly what I mean.",color=p.ink,style=MaterialTheme.typography.bodySmall,
                    modifier=Modifier.align(Alignment.End).background(p.creamDim,RoundedCornerShape(12.dp)).padding(14.dp))
                Row(
                    Modifier.widthIn(max = 213.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(painterResource(R.drawable.tour_reaction_ha), null,
                        Modifier.weight(1.3f).aspectRatio(1f).rotate(-7f).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                    Image(painterResource(R.drawable.tour_reaction_wallet), null,
                        Modifier.weight(1f).aspectRatio(1f).rotate(7f).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                }
                Row(Modifier.fillMaxWidth().background(p.creamDim,RoundedCornerShape(28.dp)).padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward,null,tint=p.ink)
                    Text("Slide to add to WhatsApp",style=MaterialTheme.typography.labelSmall,color=p.ink,modifier=Modifier.weight(1f))
                    WhatsAppMark(Modifier.size(22.dp))
                }
            }
        }
    }
}
