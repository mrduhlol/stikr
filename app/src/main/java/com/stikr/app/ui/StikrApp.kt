package com.stikr.app.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import com.stikr.app.data.StickerPack
import java.io.File
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.stikr.app.data.PackRepository
import com.stikr.app.data.HomeLibraryPrefs
import com.stikr.app.ui.neo.Neo
import com.stikr.app.ui.neo.NeoSnackbar
import com.stikr.app.ui.theme.NeoMotion
import com.stikr.app.ui.theme.AppearanceMode

private enum class Screen { HOME, PACK, EDITOR, THUMBNAIL, SETTINGS, PRIVACY }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun StikrApp(
    viewModel: MainViewModel = viewModel(),
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    onAppearanceChange: (AppearanceMode) -> Unit = {},
) {
    val context = LocalContext.current
    val libraryPrefs = remember(context) { HomeLibraryPrefs(context) }
    var pinnedPackId by remember(libraryPrefs) { mutableStateOf(libraryPrefs.pinnedPackId) }
    var recentPackId by remember(libraryPrefs) { mutableStateOf(libraryPrefs.lastOpenedPackId) }
    val homeGridState = rememberLazyGridState()
    val homeUiState = rememberSaveableStateHolder()
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    var pendingExportId by rememberSaveable { mutableStateOf<String?>(null) }
    var celebration by remember { mutableStateOf<StickerPack?>(null) }
    var thumbnailSaving by remember { mutableStateOf(false) }
    var bulkEditing by rememberSaveable { mutableStateOf(false) }
    var singleEditing by rememberSaveable { mutableStateOf(false) }
    var showLocalBackup by rememberSaveable { mutableStateOf(false) }
    var restoreUri by rememberSaveable { mutableStateOf<String?>(null) }
    var handledSharedPack by rememberSaveable { mutableStateOf(false) }
    val backupBusy by viewModel.localBackupBusy.collectAsStateWithLifecycle()
    val saveBackup = rememberLauncherForActivityResult(object : ActivityResultContracts.CreateDocument("application/zip") {
        override fun createIntent(context: android.content.Context, input: String): android.content.Intent =
            super.createIntent(context, input).putExtra(android.content.Intent.EXTRA_LOCAL_ONLY, true)
    }) { uri ->
        uri?.let { viewModel.exportLocalBackup(it) }
    }
    val openBackup = rememberLauncherForActivityResult(object : ActivityResultContracts.OpenDocument() {
        override fun createIntent(context: android.content.Context, input: Array<String>): android.content.Intent =
            super.createIntent(context, input).putExtra(android.content.Intent.EXTRA_LOCAL_ONLY, true)
    }) { uri ->
        restoreUri = uri?.toString()
    }
    val openSharedPack = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importSharedPack)
    }
    val packs by viewModel.packs.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val exportingPackId by viewModel.exportingPackId.collectAsStateWithLifecycle()
    val batch by viewModel.batch.collectAsStateWithLifecycle()
    val showTour by viewModel.showTour.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val captions by viewModel.captions.collectAsStateWithLifecycle()
    val sharedPhotoPackId by viewModel.sharedPhotoPackId.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val whatsappLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val validationError = result.data?.getStringExtra("validation_error")
        when {
            !validationError.isNullOrBlank() -> viewModel.notify("WhatsApp couldn't add this pack: $validationError")
            result.resultCode == Activity.RESULT_OK -> {
                com.stikr.app.audio.AppSounds.success()
                celebration = viewModel.packs.value.firstOrNull { it.id == pendingExportId }
                viewModel.notify("Pack added to WhatsApp")
            }
        }
        pendingExportId = null
    }

    var screen by rememberSaveable { mutableStateOf(Screen.HOME.name) }
    var packId by rememberSaveable { mutableStateOf<String?>(null) }
    // The view model closes the editor before it hands back the pack it just
    // made, so the editor's own dismissal must not send the user back to the
    // pack we came from. This flag is alive only while that hand-over is
    // pending.
    var savingToNewPack by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(message) {
        message?.let { text ->
            snackbarHostState.showSnackbar(text)
            viewModel.consumeMessage()
        }
    }

    // A save into a new pack that failed keeps the editor open and stops the
    // spinner, and the new pack never arrives: let the editor go again.
    LaunchedEffect(editor) {
        val state = editor
        if (savingToNewPack && state != null && !state.saving) savingToNewPack = false
    }

    fun openPack(id: String) {
        recentPackId = id
        libraryPrefs.lastOpenedPackId = id
        packId = id
        screen = Screen.PACK.name
    }

    fun sharePack(id: String) {
        viewModel.sharePack(id) { intent ->
            try { context.startActivity(Intent.createChooser(intent, "Share sticker pack")) }
            catch (_: ActivityNotFoundException) { viewModel.notify("No sharing apps are available") }
        }
    }

    fun openEditor(id: String) {
        bulkEditing = false
        singleEditing = false
        packId = id
        savingToNewPack = false // a fresh editor session starts clean
        viewModel.startEditor(id)
        screen = Screen.EDITOR.name
    }

    fun leaveEditor() {
        bulkEditing = false
        savingToNewPack = false
        viewModel.closeEditor()
        screen = if (singleEditing) Screen.HOME.name else Screen.PACK.name
        singleEditing = false
    }

    fun openSingleEditor(id: String) {
        bulkEditing = false
        packId = id
        singleEditing = true
        savingToNewPack = false
        screen = Screen.EDITOR.name
    }

    fun makeSticker() = viewModel.startSingleSticker { openSingleEditor(it) }

    LaunchedEffect(sharedPhotoPackId) {
        sharedPhotoPackId?.let { id ->
            openSingleEditor(id)
            viewModel.consumeSharedPhotoNavigation()
        }
    }

    // A photo shared from another app lands directly in the editor; zips still
    // go through the pack importer. Both run once per activity intake.
    LaunchedEffect(Unit) {
        val incoming = (context as? Activity)?.intent
        val sharedPhoto = SharedImageIntake.imageUri(incoming)
        if (sharedPhoto != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    sharedPhoto, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.openSharedPhoto(sharedPhoto)
        } else if (!handledSharedPack) {
            val uri = SharedImageIntake.packUri(incoming)
            if (uri != null) {
                handledSharedPack = true
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                viewModel.importSharedPack(uri)
            }
        }
    }

    fun exportPack(id: String) {
        viewModel.exportToWhatsApp(id) { intent ->
            try {
                pendingExportId = id
                whatsappLauncher.launch(intent)
            } catch (_: ActivityNotFoundException) {
                pendingExportId = null
                viewModel.notify("WhatsApp isn't available on this device")
            } catch (_: SecurityException) {
                pendingExportId = null
                viewModel.notify("Couldn't open WhatsApp. Please update WhatsApp and try again")
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Neo.palette.paper)) {
        val currentBatch = batch
        when {
            // Overlays take the whole screen and are never animated: the tour
            // first, then a batch run, then the ordinary navigation stack.
            showTour -> TourOverlay(onDone = viewModel::completeTour)

            currentBatch != null -> BatchScreen(
                // Use repository snapshots so failed deletions never disappear optimistically.
                state = if (currentBatch.phase == BatchPhase.DONE) currentBatch.copy(
                    created = currentBatch.created.map { created -> packs.firstOrNull { it.id == created.id } ?: created },
                ) else currentBatch,
                onEditSticker = { id, fileName ->
                    packId = id
                    savingToNewPack = false
                    viewModel.editSticker(id, fileName)
                    viewModel.dismissBatch()
                    screen = Screen.EDITOR.name
                },
                onShareSticker = viewModel::shareSticker,
                onDeleteSticker = viewModel::deleteSticker,
                onExport = ::exportPack,
                exportingPackId = exportingPackId,
                onCancel = viewModel::cancelBatch,
                onDone = viewModel::dismissBatch,
                onOpenPack = { id ->
                    viewModel.dismissBatch()
                    openPack(id)
                },
            )

            else -> SharedTransitionLayout {
              AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    val homeToPack = initialState == Screen.HOME.name && targetState == Screen.PACK.name
                    val packToHome = initialState == Screen.PACK.name && targetState == Screen.HOME.name
                    val forward = Screen.valueOf(targetState).ordinal > Screen.valueOf(initialState).ordinal
                    val fade = fadeIn(tween(NeoMotion.screen / 2))
                    val enter = if (homeToPack || packToHome) fade else {
                        val sign = if (forward) direction else -direction
                        slideInHorizontally(tween(NeoMotion.screen)) { width -> sign * width / 6 } + fade
                    }
                    enter togetherWith fadeOut(tween(NeoMotion.screen / 2))
                },
                label = "screen",
            ) { target ->
                val visibility = this
                val selectedCoverId = packId
                val coverState = rememberSharedContentState("home-cover/$selectedCoverId")
                val coverModifier = Modifier.sharedBounds(coverState, visibility)
                when (target) {
                    Screen.HOME.name -> homeUiState.SaveableStateProvider(Screen.HOME.name) { HomeScreen(
                        packs = packs,
                        onBackup = { showLocalBackup = true },
                        onImportPack = { openSharedPack.launch(arrayOf("application/zip", "application/octet-stream", "application/x-stikr-pack")) },
                        onOpenPack = ::openPack,
                        onCreatePack = { name -> viewModel.createPack(name) { openPack(it.id) } },
                        onCreateAnimatedPack = { name -> viewModel.createPack(name, animated = true) { openPack(it.id) } },
                        onMakeSticker = { bulkEditing = false; makeSticker() },
                        onExportSingles = ::exportPack,
                        onDeleteSingle = viewModel::deleteSticker,
                        onStartBatch = { title, author, uris, removeBackground ->
                            viewModel.startBatch(title, author, uris, removeBackground)
                        },
                        onShowTour = viewModel::replayTour,
                        onSettings = { screen = Screen.SETTINGS.name },
                        gridState = homeGridState,
                        pinnedPackId = pinnedPackId,
                        recentPackId = recentPackId,
                        onPinPack = { id ->
                            pinnedPackId = id.takeUnless { it == pinnedPackId }
                            libraryPrefs.pinnedPackId = pinnedPackId
                        },
                        onRenamePack = viewModel::renamePack,
                        onSharePack = ::sharePack,
                        packCoverModifier = { id -> if (id == selectedCoverId) coverModifier else Modifier },
                    ) }

                    Screen.PACK.name -> {
                        val pack = packs.firstOrNull { it.id == packId }
                        if (pack == null) {
                            if (screen == Screen.PACK.name) LaunchedEffect(packId) { screen = Screen.HOME.name }
                        } else {
                            PackScreen(
                                pack = pack,
                                onBack = { screen = Screen.HOME.name },
                                onRename = { viewModel.renamePack(pack.id, it) },
                                onRenameAuthor = { viewModel.renamePackAuthor(pack.id, it) },
                                onThumbnail = { screen = Screen.THUMBNAIL.name },
                                onEditPack = {
                                    pack.stickers.firstOrNull()?.let { file ->
                                        bulkEditing = true
                                        singleEditing = false
                                        viewModel.editSticker(pack.id, file)
                                        screen = Screen.EDITOR.name
                                    }
                                },
                                onDelete = {
                                    viewModel.deletePack(pack.id) {
                                        if (pinnedPackId == pack.id) {
                                            pinnedPackId = null
                                            libraryPrefs.pinnedPackId = null
                                        }
                                        if (recentPackId == pack.id) {
                                            recentPackId = null
                                            libraryPrefs.lastOpenedPackId = null
                                        }
                                        screen = Screen.HOME.name
                                    }
                                },
                                onAddSticker = { bulkEditing = false; openEditor(pack.id) },
                                onImportPhotos = { viewModel.importPhotos(pack.id, it) },
                                onImportAnimatedWebp = { viewModel.importAnimatedStickers(pack.id, it) },
                                onEditSticker = { fileName ->
                                    bulkEditing = false
                                    viewModel.editSticker(pack.id, fileName)
                                    screen = Screen.EDITOR.name
                                },
                                importState = importing?.takeIf { it.packId == pack.id },
                                onDeleteSticker = { viewModel.deleteSticker(pack.id, it) },
                                onShareSticker = { viewModel.shareSticker(pack.id, it) },
                                onDuplicateSticker = { file -> viewModel.duplicateSticker(pack.id, file) },
                                onSetTrayIcon = { file -> viewModel.setTraySticker(pack.id, file) },
                                onExport = { exportPack(pack.id) },
                                exporting = exportingPackId == pack.id,
                                onSharePack = { sharePack(pack.id) },
                                coverModifier = coverModifier,
                            )
                        }
                    }

                    Screen.THUMBNAIL.name -> {
                        val pack = packs.firstOrNull { it.id == packId }
                        if (pack == null) LaunchedEffect(Unit) { screen = Screen.HOME.name }
                        else ThumbnailEditor(
                            saving = thumbnailSaving,
                            initialFile = (pack.thumbnailImage ?: pack.stickers.firstOrNull())?.let {
                                File(context.filesDir, "packs/${pack.id}/$it")
                            },
                            onSave = { bytes ->
                                thumbnailSaving = true
                                viewModel.setPackThumbnail(pack.id, bytes) { saved ->
                                    thumbnailSaving = false
                                    if (saved) screen = Screen.PACK.name
                                }
                            },
                            onBack = { screen = Screen.PACK.name },
                        )
                    }

                    Screen.SETTINGS.name -> SettingsScreen(
                        mode = appearanceMode,
                        onSelect = onAppearanceChange,
                        onBack = { screen = Screen.HOME.name },
                        onPrivacy = { screen = Screen.PRIVACY.name },
                    )

                    Screen.PRIVACY.name -> PrivacyScreen(
                        onBack = { screen = Screen.SETTINGS.name },
                    )

                    Screen.EDITOR.name -> {
                        val state = editor
                        if (state == null) {
                            // Also hit while the editor animates out after closing.
                            // While a new pack is being made, the dismissal waits
                            // for it instead of jumping back to the old pack.
                            if (screen == Screen.EDITOR.name && !savingToNewPack) {
                                LaunchedEffect(Unit) { screen = Screen.PACK.name }
                            }
                        } else {
                            val pack = packs.firstOrNull { it.id == state.packId }
                            EditorScreen(
                                state = state,
                                packName = pack?.name.orEmpty(),
                                onPick = viewModel::loadImage,
                                onCutout = viewModel::setCutout,
                                onStyle = viewModel::setStyle,
                                bulkEdit = bulkEditing,
                                onSave = {
                                    if (bulkEditing) viewModel.applyPackStyle { bulkEditing = false; leaveEditor() }
                                    else viewModel.saveSticker { leaveEditor() }
                                },
                                onSaveAndExport = if (singleEditing && !bulkEditing) ({
                                    val savedPackId = state.packId
                                    viewModel.saveSticker {
                                        leaveEditor()
                                        exportPack(savedPackId)
                                    }
                                }) else null,
                                onSaveNew = {
                                    savingToNewPack = true
                                    viewModel.saveStickerToNewPack { newPack ->
                                        savingToNewPack = false
                                        openPack(newPack.id)
                                    }
                                },
                                // A full pack can't take another sticker; the editor
                                // offers a fresh one instead.
                                packFull = state.editingFileName == null && (pack?.stickerCount ?: 0) >= PackRepository.MAX_WHATSAPP_STICKERS,
                                recentCaptions = captions,
                                onBack = { leaveEditor() },
                            )
                        }
                    }
                }
              }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(start = 16.dp, end = 16.dp, bottom = 96.dp),
        ) { data ->
            NeoSnackbar(data)
        }
        if (showLocalBackup) LocalBackupPanel(
            busy = backupBusy,
            onExport = { saveBackup.launch("stikr-backup-${java.time.LocalDate.now()}.zip") },
            onRestore = { openBackup.launch(arrayOf("application/zip", "application/octet-stream")) },
            onDismiss = { showLocalBackup = false },
        )
        restoreUri?.let { selected -> ConfirmDialog(
            kicker = "", title = "Restore this backup?",
            body = "Missing packs will be restored. For matching packs, the newer version is kept; local data wins ties.",
            confirmLabel = "Restore", dismissLabel = "Cancel",
            onDismiss = { restoreUri = null },
            onConfirm = { restoreUri = null; viewModel.restoreLocalBackup(android.net.Uri.parse(selected)) },
        ) }
        celebration?.let { pack -> PackAddedCelebration(pack) { celebration = null } }
    }

    // The editor owns its own back press — it asks before dropping a picked
    // photo — so this one only handles the pack screen. Compose gives the
    // press to the most recently composed *enabled* handler, and this one is
    // composed after the content: keep it disabled while an overlay is
    // showing, so TourOverlay (swallow) and BatchScreen (stop confirm / done)
    // keep their own back behaviour.
    BackHandler(enabled = screen == Screen.PACK.name && !showTour && batch == null) {
        screen = Screen.HOME.name
    }
}
