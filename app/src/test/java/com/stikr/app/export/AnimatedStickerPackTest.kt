package com.stikr.app.export

import android.content.Context
import android.content.pm.ProviderInfo
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.stikr.app.data.PackRepository
import com.stikr.app.data.backup.BackupArchive
import com.stikr.app.render.StickerCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AnimatedStickerPackTest {
    @get:Rule val folder = TemporaryFolder()

    /** Builds a synthetic RFC 9649 animated WebP container with the given canvas size and ANMF frame durations. */
    private fun syntheticAnimatedWebp(
        width: Int = 512,
        height: Int = 512,
        frameDurationsMs: List<Int> = listOf(100, 100),
        extraPayloadBytes: Int = 0,
    ): ByteArray {
        val body = ByteArrayOutputStream()
        fun writeU24(v: Int) {
            body.write(v and 0xFF)
            body.write((v ushr 8) and 0xFF)
            body.write((v ushr 16) and 0xFF)
        }
        fun writeU32(out: ByteArrayOutputStream, v: Int) {
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
            out.write((v ushr 16) and 0xFF)
            out.write((v ushr 24) and 0xFF)
        }

        body.write("WEBP".toByteArray(Charsets.US_ASCII))
        // VP8X chunk (10 bytes): animation (0x02) + alpha (0x10)
        body.write("VP8X".toByteArray(Charsets.US_ASCII))
        writeU32(body, 10)
        body.write(0x12)
        body.write(byteArrayOf(0, 0, 0))
        writeU24(width - 1)
        writeU24(height - 1)

        // ANIM chunk (6 bytes): background color + loop count
        body.write("ANIM".toByteArray(Charsets.US_ASCII))
        writeU32(body, 6)
        body.write(byteArrayOf(0, 0, 0, 0, 0, 0))

        // ANMF chunks (16-byte header + minimal frame payload)
        frameDurationsMs.forEachIndexed { index, duration ->
            val payloadSize = 16 + if (index == 0) extraPayloadBytes else 0
            body.write("ANMF".toByteArray(Charsets.US_ASCII))
            writeU32(body, payloadSize)
            writeU24(0) // frame X
            writeU24(0) // frame Y
            writeU24(width - 1)
            writeU24(height - 1)
            writeU24(duration)
            body.write(0) // flags
            if (index == 0 && extraPayloadBytes > 0) {
                body.write(ByteArray(extraPayloadBytes))
            }
            if (payloadSize % 2 == 1) body.write(0)
        }

        val payload = body.toByteArray()
        val riff = ByteArrayOutputStream(payload.size + 8)
        riff.write("RIFF".toByteArray(Charsets.US_ASCII))
        writeU32(riff, payload.size)
        riff.write(payload)
        return riff.toByteArray()
    }

    @Test
    fun enforcesSeparateStaticAndAnimatedPacksAndOfficialConstraints() {
        val repo = PackRepository(folder.newFolder("packs"))
        val animatedPack = repo.createPack("Animated Pack", animated = true)
        val staticPack = repo.createPack("Static Pack")

        val validAnim = syntheticAnimatedWebp(512, 512, listOf(120, 120, 160))
        val info = StickerCodec.validateAnimatedSticker(validAnim)
        assertEquals(512, info.width)
        assertEquals(512, info.height)
        assertEquals(3, info.frameCount)
        assertEquals(120, info.minFrameDurationMs)
        assertEquals(400, info.totalDurationMs)

        // Accepted in animated pack, rejected in static pack.
        val updated = repo.addSticker(animatedPack.id, validAnim, "anim1.webp")
        assertNotNull(updated)
        assertTrue(updated!!.animated)
        assertTrue(runCatching { repo.addSticker(staticPack.id, validAnim, "anim1.webp") }.isFailure)

        // Static bytes rejected in animated pack.
        val staticBytes = byteArrayOf(1, 2, 3, 4)
        assertTrue(runCatching { repo.addSticker(animatedPack.id, staticBytes, "static.webp") }.isFailure)

        // Invalid frame duration (< 8 ms), total duration (> 10s), dimensions (!= 512), and size (> 500 KB).
        assertTrue(runCatching { StickerCodec.validateAnimatedSticker(syntheticAnimatedWebp(frameDurationsMs = listOf(4, 100))) }.isFailure)
        assertTrue(runCatching { StickerCodec.validateAnimatedSticker(syntheticAnimatedWebp(frameDurationsMs = listOf(5000, 5001))) }.isFailure)
        assertTrue(runCatching { StickerCodec.validateAnimatedSticker(syntheticAnimatedWebp(width = 256, height = 256)) }.isFailure)
        assertTrue(runCatching { StickerCodec.validateAnimatedSticker(syntheticAnimatedWebp(extraPayloadBytes = StickerCodec.MAX_ANIMATED_STICKER_BYTES)) }.isFailure)
    }

    @Test
    fun contentProviderExportsAnimatedStickerPackFlagAccurately() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packsRoot = File(context.filesDir, "packs").apply { deleteRecursively() }
        val repo = PackRepository(packsRoot)
        val staticPack = repo.createPack("Static")
        val animatedPack = repo.createPack("Animated", animated = true)
        repo.addSticker(animatedPack.id, syntheticAnimatedWebp(), "a1.webp")

        val authority = PackExporter.authority(context)
        val providerInfo = ProviderInfo().apply { this.authority = authority }
        val provider = Robolectric.buildContentProvider(StickerPackContentProvider::class.java)
            .create(providerInfo)
            .get()

        fun queryAnimatedFlag(packId: String): Int {
            val uri = Uri.parse("content://$authority/metadata/$packId")
            provider.query(uri, null, null, null, null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                return cursor.getInt(cursor.getColumnIndexOrThrow("animated_sticker_pack"))
            }
        }

        assertEquals(0, queryAnimatedFlag(staticPack.id))
        assertEquals(1, queryAnimatedFlag(animatedPack.id))
    }

    @Test
    fun backupArchiveRoundtripsAnimatedPackAndRejectsMixedStaticSticker() {
        val source = PackRepository(folder.newFolder("anim-backup-src"))
        val pack = source.createPack("Loopers", animated = true)
        source.addSticker(pack.id, syntheticAnimatedWebp(frameDurationsMs = listOf(80, 120)), "loop.webp")

        val archive = File(folder.root, "animated-backup.zip")
        source.exportBackup(archive)

        val target = PackRepository(folder.newFolder("anim-backup-dst"))
        assertEquals(1, target.importBackup(archive))
        val restored = target.getPack(pack.id)!!
        assertTrue(restored.animated)
        assertEquals(listOf("loop.webp"), restored.stickers)

        // Injecting a static sticker into an animated pack archive is rejected.
        val mixedArchive = File(folder.root, "mixed-animated.zip")
        val packJson = """{"id":"${pack.id}","name":"Loopers","author":"stikr","createdAt":1,"stickers":["bad.webp"],"contentVersion":2,"animated":true}"""
        ZipOutputStream(mixedArchive.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("packs/${pack.id}/pack.json"))
            zip.write(packJson.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("packs/${pack.id}/bad.webp"))
            zip.write(byteArrayOf(1, 2, 3, 4))
            zip.closeEntry()
        }
        assertTrue(runCatching { BackupArchive.validate(mixedArchive, folder.root).close() }.isFailure)
    }
}
