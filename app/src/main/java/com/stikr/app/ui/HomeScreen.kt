package com.stikr.app.ui

import android.net.Uri
import androidx.compose.ui.res.painterResource
import com.stikr.app.R
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Build
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import com.stikr.app.data.PackRepository
import com.stikr.app.data.StickerPack
import com.stikr.app.ui.neo.*
import com.stikr.app.ui.theme.NeoDimens
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    packs: List<StickerPack>,
    onOpenPack: (String) -> Unit,
    onCreatePack: (String) -> Unit,
    onMakeSticker: () -> Unit,
    onStartBatch: (String, String, List<Uri>, Boolean) -> Unit,
    onShowTour: () -> Unit,
    onSettings: () -> Unit = {},
    onExportSingles: (String) -> Unit = {},
    onDeleteSingle: (String, String) -> Unit = { _, _ -> },
    onBackup: () -> Unit = {},
    onImportPack: () -> Unit = {},
    pinnedPackId: String? = null,
    recentPackId: String? = null,
    onPinPack: ((String) -> Unit)? = null,
    onRenamePack: ((String, String) -> Unit)? = null,
    onSharePack: ((String) -> Unit)? = null,
    gridState: LazyGridState = rememberLazyGridState(),
    packCoverModifier: (String) -> Modifier = { Modifier },
    onCreateAnimatedPack: ((String) -> Unit)? = null,
) {
    val palette=Neo.palette
    val haptics = rememberHaptics()
    var showCreateBatch by rememberSaveable { mutableStateOf(false) }
    var pendingTitle by rememberSaveable { mutableStateOf("") }
    var pendingAuthor by rememberSaveable { mutableStateOf(PackRepository.DEFAULT_AUTHOR) }
    var pendingRemoveBackground by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Pair<StickerPack,String>?>(null) }
    var exportPack by remember { mutableStateOf<StickerPack?>(null) }
    var deleteSingle by remember { mutableStateOf<Pair<StickerPack,String>?>(null) }
    var showCreateMenu by rememberSaveable { mutableStateOf(false) }
    var showCreatePackDialog by rememberSaveable { mutableStateOf(false) }
    var newPackAnimated by rememberSaveable { mutableStateOf(true) }
    var showStudioOptions by rememberSaveable { mutableStateOf(false) }
    var showPackSearch by rememberSaveable { mutableStateOf(false) }
    var packQuery by rememberSaveable { mutableStateOf("") }
    var packOrder by rememberSaveable { mutableStateOf(PackOrder.Collection) }
    var showPackOrder by remember { mutableStateOf(false) }
    var libraryTab by rememberSaveable { mutableStateOf(HomeLibraryTab.Packs) }
    var packMenuId by remember { mutableStateOf<String?>(null) }
    var renamePackId by rememberSaveable { mutableStateOf<String?>(null) }
    val state = gridState
    val singles=packs.filter { it.isSingles }.flatMap { pack -> pack.stickers.filterNot { it in pack.starterStickers }.map { pack to it } }
    val normal=packs.filterNot { it.isSingles }
    val actionPack = normal.firstOrNull { it.id == packMenuId }
    val recentPack = normal.firstOrNull { it.id == recentPackId && it.id != pinnedPackId }
    val hasPackActions = onPinPack != null || onRenamePack != null || onSharePack != null
    val matchingPacks = remember(normal, packQuery, packOrder, pinnedPackId) {
        val query = packQuery.trim()
        val filtered = normal.filter { pack ->
            pack.name.contains(query, ignoreCase = true) || pack.author.contains(query, ignoreCase = true)
        }
        val ordered = when (packOrder) {
            PackOrder.Collection -> filtered
            PackOrder.Name -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            PackOrder.StickerCount -> filtered.sortedByDescending { it.stickerCount }
        }
        ordered.sortedBy { it.id != pinnedPackId }
    }
    val root=File(LocalContext.current.filesDir,"packs")
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris -> if(uris.isNotEmpty()) onStartBatch(pendingTitle,pendingAuthor,uris,pendingRemoveBackground) }
    val bars=WindowInsets.safeDrawing.asPaddingValues()
    val backdrop = remember { HomeGlassBackdrop() }
    Box(
        Modifier.fillMaxSize()
            .homeGlassBackdrop(backdrop)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (libraryTab == HomeLibraryTab.Packs) 2 else 3),
            state = state,
            modifier = Modifier.fillMaxSize().blur(
                when {
                    actionPack != null || showCreateMenu || showStudioOptions -> 12.dp
                    exportPack != null || deleteSingle != null -> 6.dp
                    else -> 0.dp
                },
            ),
            contentPadding = PaddingValues(start = 16.dp, top = bars.calculateTopPadding() + 8.dp, end = 16.dp, bottom = bars.calculateBottomPadding() + 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span={GridItemSpan(maxLineSpan)},key="brand") { Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Image(painterResource(R.drawable.stikr_ghost),"stikr",Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)))
                Spacer(Modifier.weight(1f))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onImportPack,
                        modifier = Modifier.homeGlassLens(backdrop, HomeClearTint),
                    ) { Text("Import pack", color = Color.White) }
                    IconButton(
                        onClick = { showStudioOptions = true },
                        modifier = Modifier.homeGlassLens(backdrop, HomeClearTint),
                    ) {
                        Icon(Icons.Default.MoreVert, "Studio options", Modifier.rotate(90f), tint = Color.White)
                    }
                }
            } }
            item(span = { GridItemSpan(maxLineSpan) }, key = "create") {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Your collection",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.ink,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { showCreateMenu = true },
                        modifier = Modifier.homeGlassLens(backdrop, HomeLimeTint),
                    ) {
                        Icon(Icons.Default.Add, null, Modifier.size(17.dp), tint = HomeLime)
                        Spacer(Modifier.width(4.dp))
                        Text("Create", color = palette.ink, fontWeight = FontWeight.Bold)
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "library-tabs") {
                Box(Modifier.fillMaxWidth()) {
                    HomeLibraryTabs(libraryTab, backdrop, onSelect = { libraryTab = it })
                }
            }
            if (libraryTab == HomeLibraryTab.Singles) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "singles-header") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Single stickers", style = MaterialTheme.typography.titleMedium, color = palette.ink)
                        Text("${singles.size} saved", style = MaterialTheme.typography.bodySmall, color = palette.muted)
                    }
                }
                items(singles, key = { (pack, name) -> "single/${pack.id}/$name" }) { (pack, name) ->
                    Box {
                        val showActions = { selected = pack to name }
                        Surface(
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                                .semantics { contentDescription = "Single sticker" }
                                .combinedClickable(
                                    onClick = showActions,
                                    onClickLabel = "Sticker actions",
                                    onLongClick = showActions,
                                    onLongClickLabel = "Sticker actions",
                                ),
                            shape = RoundedCornerShape(13.dp),
                            color = palette.card,
                            border = BorderStroke(1.dp, palette.muted.copy(alpha = .22f)),
                        ) {
                            StickerImage(root.resolve(pack.id).resolve(name), null, Modifier.padding(7.dp).fillMaxSize())
                        }
                        DropdownMenu(
                            expanded = selected?.first?.id == pack.id && selected?.second == name,
                            onDismissRequest = { selected = null },
                        ) {
                            DropdownMenuItem(text = { Text("Add to WhatsApp") }, onClick = { selected = null; exportPack = pack })
                            DropdownMenuItem(text = { Text("Delete") }, onClick = { selected = null; deleteSingle = pack to name })
                        }
                    }
                }
                if (singles.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "empty-singles") {
                        Text("Your single stickers will collect here.", color = palette.muted, modifier = Modifier.padding(vertical = 16.dp))
                    }
                }
            } else {
                item(span = { GridItemSpan(maxLineSpan) }, key = "your-packs") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (normal.size == 1) "1 pack" else "${normal.size} packs",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                            modifier = Modifier.weight(1f),
                        )
                        if (normal.isNotEmpty()) IconButton(
                            onClick = { showPackSearch = !showPackSearch },
                            modifier = Modifier.homeGlassLens(backdrop, HomeClearTint),
                        ) {
                            Icon(Icons.Default.Search, "Search and sort packs", tint = palette.ink)
                        }
                    }
                }
                if (normal.isNotEmpty() && (showPackSearch || packQuery.isNotBlank())) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "browse-packs") {
                        Column {
                            OutlinedTextField(
                                value = packQuery,
                                onValueChange = { packQuery = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Search packs") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                trailingIcon = if (packQuery.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { packQuery = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = "Clear pack search")
                                        }
                                    }
                                } else null,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                shape = RoundedCornerShape(13.dp),
                            )
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) {
                                    if (packQuery.isNotBlank() && matchingPacks.isNotEmpty()) {
                                        Text(
                                            "${matchingPacks.size} of ${normal.size} packs",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.muted,
                                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                        )
                                    }
                                }
                                Box {
                                    TextButton(onClick = { showPackOrder = true }) {
                                        Text("Sort by: ${packOrder.label}", color = palette.ink)
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp), tint = palette.muted)
                                    }
                                    DropdownMenu(expanded = showPackOrder, onDismissRequest = { showPackOrder = false }) {
                                        PackOrder.entries.forEach { order ->
                                            DropdownMenuItem(
                                                text = { Text(order.label) },
                                                modifier = Modifier.semantics { this.selected = order == packOrder },
                                                onClick = { packOrder = order; showPackOrder = false },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (recentPack != null && packQuery.isBlank()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "recent-pack") {
                        HomeRecentPack(recentPack.name) { onOpenPack(recentPack.id) }
                    }
                }
                items(matchingPacks, key = { it.id }) { pack ->
                    HomePackCard(
                        pack = pack,
                        pinned = pinnedPackId == pack.id,
                        onOpen = { onOpenPack(pack.id) },
                        onActions = if (hasPackActions) { { packMenuId = pack.id } } else null,
                        coverModifier = packCoverModifier(pack.id),
                    )
                }
                }
                if (matchingPacks.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "empty-packs") {
                        Text(
                            if (normal.isEmpty()) "Create your first pack above." else "No packs match your search.",
                            color = palette.muted,
                            modifier = Modifier.padding(vertical = 24.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                }
            }
        }
    }
    if (showCreateMenu) {
        HomeGlassMenu("Create", onClose = { showCreateMenu = false }) {
            HomeGlassAction("Create a sticker pack") { showCreateMenu = false; showCreateBatch = true }
            if (onCreateAnimatedPack != null) {
                HomeGlassAction("Create an animated pack") {
                    showCreateMenu = false
                    newPackAnimated = true
                    showCreatePackDialog = true
                }
            }
            HomeGlassAction("Create a sticker") { showCreateMenu = false; onMakeSticker() }
        }
    }
    if (showCreatePackDialog) {
        NameDialog(
            title = "New pack",
            confirmLabel = "Create",
            initial = "",
            onDismiss = { showCreatePackDialog = false },
            onConfirm = { name ->
                showCreatePackDialog = false
                if (newPackAnimated) onCreateAnimatedPack?.invoke(name) else onCreatePack(name)
            },
            kicker = "Pack type & name",
            animated = newPackAnimated,
            onAnimatedChange = { newPackAnimated = it },
        )
    }
    if (showStudioOptions) {
        HomeGlassMenu("Studio options", onClose = { showStudioOptions = false }) {
            HomeGlassAction("Local backup") { showStudioOptions = false; onBackup() }
            SoundToggle()
        }
    }
    actionPack?.let { pack ->
        HomeGlassMenu(pack.name, onClose = { packMenuId = null }) {
            onPinPack?.let { pin ->
                HomeGlassAction(if (pinnedPackId == pack.id) "Unpin pack" else "Pin pack") {
                    haptics(NeoHaptic.Confirm)
                    packMenuId = null
                    pin(pack.id)
                }
            }
            if (onRenamePack != null) HomeGlassAction("Rename pack") {
                packMenuId = null
                renamePackId = pack.id
            }
            onSharePack?.let { share ->
                HomeGlassAction("Share pack") { packMenuId = null; share(pack.id) }
            }
        }
    }
    normal.firstOrNull { it.id == renamePackId }?.let { pack ->
        NameDialog(
            title = "Rename pack",
            confirmLabel = "Save",
            initial = pack.name,
            onDismiss = { renamePackId = null },
            onConfirm = { name -> renamePackId = null; onRenamePack?.invoke(pack.id, name) },
            kicker = "",
        )
    }
    exportPack?.let { pack -> Dialog(onDismissRequest={exportPack=null}) { Surface(shape=RoundedCornerShape(23.dp),color=palette.card) { Column(Modifier.padding(22.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        WhatsAppMark(Modifier.padding(top=8.dp,bottom=18.dp).size(34.dp))
        Text("Take your singles along.",style=MaterialTheme.typography.headlineSmall,color=palette.ink)
        Text("WhatsApp will import all ${pack.stickerCount} stickers in your Stikr pack.",style=MaterialTheme.typography.bodyMedium,color=palette.muted,modifier=Modifier.padding(vertical=16.dp))
        WhatsAppPackAction(pack.stickerCount,false) { exportPack=null;onExportSingles(pack.id) }
        TextButton(onClick={exportPack=null}) { Text("Close") }
    } } } }
    deleteSingle?.let { (pack,name) -> ConfirmDialog(kicker="",title="Delete this sticker?",body="It will be removed from your singles. Copies already in WhatsApp will stay.",confirmLabel="Delete",dismissLabel="Keep sticker",onDismiss={deleteSingle=null},onConfirm={deleteSingle=null;onDeleteSingle(pack.id,name)}) }
    if(showCreateBatch) CreateBatchDialog(onDismiss={showCreateBatch=false},onConfirm={title,author,removeBackground -> showCreateBatch=false;pendingTitle=title;pendingAuthor=author;pendingRemoveBackground=removeBackground;picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
}

private enum class PackOrder(val label: String) {
    Collection("Collection order"),
    Name("Name A–Z"),
    StickerCount("Most stickers"),
}

private enum class HomeLibraryTab(val label: String) {
    Packs("Packs"),
    Singles("Singles"),
}

private val HomeLime = Color(0xFFD0F37D)
private val HomeClearTint = Color(0x105A8CCB)
private val HomeLimeTint = Color(0x4D467539)

@Composable
private fun HomeLibraryTabs(
    selectedTab: HomeLibraryTab,
    backdrop: HomeGlassBackdrop,
    onSelect: (HomeLibraryTab) -> Unit,
) {
    Row(
        Modifier.selectableGroup()
            .homeGlassLens(backdrop, HomeClearTint)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        HomeLibraryTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            Box(
                Modifier.widthIn(min = 82.dp).heightIn(min = 48.dp)
                    .then(
                        if (selected) Modifier.homeGlassLens(backdrop, HomeLimeTint)
                        else Modifier.clip(CircleShape),
                    )
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(tab) })
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    tab.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) HomeLime else Color(0xFFD6E5ED),
                )
            }
        }
    }
}

@Composable
private fun HomeRecentPack(name: String, onClick: () -> Unit) {
    val palette = Neo.palette
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp),
        color = Color(0xFF222A1B),
        contentColor = palette.ink,
    ) {
        Row(
            Modifier.heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Recently opened", style = MaterialTheme.typography.labelSmall, color = palette.muted)
                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun HomeGlassMenu(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onClose) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(.08f) }
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier.widthIn(max = 370.dp).fillMaxWidth()
                .shadow(14.dp, shape, clip = false)
                .neoGlass(
                    tint = Color(0xFF172331),
                    shape = shape,
                    opacity = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) .46f else .86f,
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                TextButton(
                    onClick = onClose,
                    modifier = Modifier.neoGlass(Color(0xFF365773), CircleShape, opacity = .30f),
                ) { Text("Close", color = Color.White) }
            }
            Spacer(Modifier.height(4.dp))
            content()
        }
    }
}

@Composable
internal fun HomeGlassAction(label: String, onClick: () -> Unit) {
    HorizontalDivider(color = Color.White.copy(alpha = .18f))
    Box(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Color.White)
    }
}

/** One dialog for both "New pack" and "Rename pack". */
@Composable
fun NameDialog(
    title: String,
    confirmLabel: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    kicker: String = "Pack name",
    animated: Boolean? = null,
    onAnimatedChange: ((Boolean) -> Unit)? = null,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    NeoDialog(
        onDismiss = onDismiss,
        title = title,
        kicker = kicker,
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NeoTextField(
                    value = name,
                    onValueChange = { name = it.take(MAX_PACK_NAME) },
                    label = "Name",
                    placeholder = "Untitled pack",
                    focusRequester = focus,
                )
                if (animated != null && onAnimatedChange != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (!animated) {
                            NeoButton(
                                text = "Static",
                                onClick = { onAnimatedChange(false) },
                                modifier = Modifier.weight(1f),
                                shadow = NeoDimens.shadowSmall,
                                contentPadding = PaddingValues(vertical = 10.dp),
                            )
                            NeoOutlinedButton(
                                text = "Animated",
                                onClick = { onAnimatedChange(true) },
                                modifier = Modifier.weight(1f),
                                shadow = NeoDimens.shadowSmall,
                                contentPadding = PaddingValues(vertical = 10.dp),
                            )
                        } else {
                            NeoOutlinedButton(
                                text = "Static",
                                onClick = { onAnimatedChange(false) },
                                modifier = Modifier.weight(1f),
                                shadow = NeoDimens.shadowSmall,
                                contentPadding = PaddingValues(vertical = 10.dp),
                            )
                            NeoButton(
                                text = "Animated",
                                onClick = { onAnimatedChange(true) },
                                modifier = Modifier.weight(1f),
                                shadow = NeoDimens.shadowSmall,
                                contentPadding = PaddingValues(vertical = 10.dp),
                            )
                        }
                    }
                    Text(
                        if (animated) "Accepts pre-encoded 512×512 animated WebP stickers (≤500 KB, ≤10s)."
                        else "Static photo stickers (≤100 KB each).",
                        style = MaterialTheme.typography.bodySmall,
                        color = Neo.palette.muted,
                    )
                }
            }
        },
        actions = {
            NeoOutlinedButton(
                text = "Cancel",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                shadow = NeoDimens.shadowSmall,
                contentPadding = PaddingValues(vertical = 14.dp),
            )
            NeoButton(
                text = confirmLabel,
                onClick = { onConfirm(name.trim().ifEmpty { "Untitled pack" }) },
                modifier = Modifier.weight(1f),
                shadow = NeoDimens.shadowSmall,
                haptic = NeoHaptic.Confirm,
                contentPadding = PaddingValues(vertical = 14.dp),
            )
        },
    )
}

/** WhatsApp shows at most 128 characters of a pack name. */
private const val MAX_PACK_NAME = 128
