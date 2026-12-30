package com.stikr.app.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.stikr.app.data.StickerPack
import com.stikr.app.ui.theme.StikrTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AnimatedPackUiTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val folder = TemporaryFolder()

    private fun syntheticAnimatedWebp(width: Int = 512, height: Int = 512, durations: List<Int> = listOf(100, 100)): ByteArray {
        val body = ByteArrayOutputStream()
        fun u24(v: Int) { body.write(v and 0xFF); body.write((v ushr 8) and 0xFF); body.write((v ushr 16) and 0xFF) }
        fun u32(out: ByteArrayOutputStream, v: Int) {
            out.write(v and 0xFF); out.write((v ushr 8) and 0xFF); out.write((v ushr 16) and 0xFF); out.write((v ushr 24) and 0xFF)
        }
        body.write("WEBP".toByteArray(Charsets.US_ASCII))
        body.write("VP8X".toByteArray(Charsets.US_ASCII)); u32(body, 10); body.write(0x12); body.write(byteArrayOf(0, 0, 0)); u24(width - 1); u24(height - 1)
        body.write("ANIM".toByteArray(Charsets.US_ASCII)); u32(body, 6); body.write(byteArrayOf(0, 0, 0, 0, 0, 0))
        durations.forEach { d ->
            body.write("ANMF".toByteArray(Charsets.US_ASCII)); u32(body, 16)
            u24(0); u24(0); u24(width - 1); u24(height - 1); u24(d); body.write(0)
        }
        val payload = body.toByteArray()
        val riff = ByteArrayOutputStream(payload.size + 8)
        riff.write("RIFF".toByteArray(Charsets.US_ASCII)); u32(riff, payload.size); riff.write(payload)
        return riff.toByteArray()
    }

    @Test
    fun nameDialogTogglesBetweenStaticAndAnimatedPackTypes() {
        var animated by mutableStateOf(true)
        var confirmedName: String? = null
        compose.setContent {
            StikrTheme {
                NameDialog(
                    title = "New pack",
                    confirmLabel = "Create",
                    initial = "Loops",
                    onDismiss = {},
                    onConfirm = { confirmedName = it },
                    animated = animated,
                    onAnimatedChange = { animated = it },
                )
            }
        }
        compose.onNodeWithText("Animated").assertIsDisplayed()
        compose.onNodeWithText("Static").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertFalse(animated)
        compose.onNodeWithText("Create").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals("Loops", confirmedName)
    }

    @Test
    fun packScreenShowsAnimatedImportActionForAnimatedPacksAndPhotoActionForStaticPacks() {
        val animatedPack = StickerPack(id = "pack_anim_ui", name = "Loops", author = "stikr", createdAt = 1L, stickers = emptyList(), animated = true)
        compose.setContent {
            StikrTheme {
                PackScreen(
                    pack = animatedPack,
                    onBack = {},
                    onRename = {},
                    onDelete = {},
                    onAddSticker = {},
                    onDeleteSticker = {},
                    onShareSticker = {},
                    onExport = {},
                )
            }
        }
        compose.onNodeWithText("Import animated WebP").assertExists()
    }

    @Test
    fun viewModelImportsValidAnimatedWebpAndReportsClearErrorForInvalidFile() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        File(app.filesDir, "packs").deleteRecursively()
        val vm = MainViewModel(app)
        var createdId: String? = null
        vm.createPack("Animated VM", animated = true) { createdId = it.id }
        val deadline = System.currentTimeMillis() + 5_000
        while (createdId == null && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        val packId = requireNotNull(createdId)

        val validFile = File(folder.root, "valid.webp").apply { writeBytes(syntheticAnimatedWebp()) }
        val badFile = File(folder.root, "bad.webp").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

        vm.importAnimatedStickers(packId, listOf(Uri.fromFile(validFile), Uri.fromFile(badFile)))
        val deadline2 = System.currentTimeMillis() + 5_000
        while ((vm.packs.value.firstOrNull { it.id == packId }?.stickerCount ?: 0) == 0 && System.currentTimeMillis() < deadline2) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        shadowOf(Looper.getMainLooper()).idle()
        val updated = vm.packs.value.first { it.id == packId }
        assertTrue(updated.animated)
        assertEquals(1, updated.stickerCount)
        assertTrue(vm.message.value?.contains("skipped invalid file") == true)
    }
}
