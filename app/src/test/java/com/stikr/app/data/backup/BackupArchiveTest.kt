package com.stikr.app.data.backup

import com.stikr.app.data.PackRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class BackupArchiveTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun exportCapturesPackAssetsAndNoTemporaryFiles() {
        val root = folder.newFolder("library")
        val repository = PackRepository(root)
        val pack = repository.createPack("Saved")
        repository.addSticker(pack.id, byteArrayOf(1, 2, 3), "face.webp", source = byteArrayOf(4, 5), editData = "{\"rotation\":2}")
        repository.setPackThumbnail(pack.id, byteArrayOf(6))
        repository.setTrayImage(pack.id, byteArrayOf(7), "tray.png")
        val archive = File(folder.root, "backup.zip")

        repository.exportBackup(archive)

        val unpacked = BackupArchive.validate(archive, folder.root).use { valid ->
            val packFiles = valid.packs.single().files
            assertEquals(setOf("pack.json", "face.webp", "face.webp.source.png", "face.webp.edit.json", "thumbnail.png", "tray.png"), packFiles.keys)
            assertEquals("{\"rotation\":2}", packFiles.getValue("face.webp.edit.json").readText())
            true
        }
        assertTrue(unpacked)
        assertEquals(setOf("library", "backup.zip"), folder.root.list()!!.toSet())
    }

    @Test fun importKeepsNewerLocalPackAndInstallsNewArchivePack() {
        val sourceRepo = PackRepository(folder.newFolder("source"))
        val incoming = sourceRepo.createPack("Cloud")
        sourceRepo.addSticker(incoming.id, byteArrayOf(1), "cloud.webp")
        val archive = File(folder.root, "cloud.zip")
        sourceRepo.exportBackup(archive)

        val localRepo = PackRepository(folder.newFolder("local"))
        val localRoot = File(folder.root, "local")
        val original = File(localRoot, incoming.id)
        original.mkdirs()
        File(sourceRepoDir(sourceRepo, incoming.id), "pack.json").copyTo(File(original, "pack.json"))
        File(sourceRepoDir(sourceRepo, incoming.id), "cloud.webp").copyTo(File(original, "cloud.webp"))
        val localJson = File(original, "pack.json")
        localJson.writeText(localJson.readText().replace("\"name\":\"Cloud\"", "\"name\":\"Newer local\"").replace("\"contentVersion\":2", "\"contentVersion\":99"))
        val second = localRepo.createPack("Keep me")

        assertEquals(0, localRepo.importBackup(archive))
        assertEquals("Newer local", localRepo.getPack(incoming.id)!!.name)
        assertEquals("Keep me", localRepo.getPack(second.id)!!.name)
    }

    @Test fun invalidArchiveDoesNotMutateExistingLibrary() {
        val root = folder.newFolder("library")
        val repository = PackRepository(root)
        val local = repository.createPack("Keep")
        val before = File(root, local.id).list()!!.toSet()
        val bad = File(folder.root, "bad.zip")
        ZipOutputStream(bad.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("../outside"))
            zip.write(byteArrayOf(1))
            zip.closeEntry()
        }

        val failed = runCatching { repository.importBackup(bad) }.isFailure

        assertTrue(failed)
        assertEquals(before, File(root, local.id).list()!!.toSet())
        assertTrue(repository.getPack(local.id) != null)
        assertFalse(File(folder.root, "outside").exists())
    }

    @Test fun restoringImportedStickersPreservesIdentityAndNewerChanges() {
        val source = PackRepository(folder.newFolder("roundtrip-source"))
        val created = source.createPack("Original")
        source.addSticker(created.id, byteArrayOf(1, 2), "import.webp")
        val before = source.getPack(created.id)!!
        val archive = File(folder.root, "roundtrip.zip")
        source.exportBackup(archive)
        val target = PackRepository(folder.newFolder("roundtrip-target"))
        assertEquals(1, target.importBackup(archive))
        assertEquals(before.displayId, target.getPack(created.id)!!.displayId)
        assertEquals(before.stickers, target.getPack(created.id)!!.stickers)
        assertEquals(0, target.importBackup(archive))
        source.renamePack(created.id, "Updated")
        source.exportBackup(archive)
        assertEquals(1, target.importBackup(archive))
        assertEquals("Updated", target.getPack(created.id)!!.name)
        assertEquals(before.displayId, target.getPack(created.id)!!.displayId)
    }

    @Test fun legacyBackupWithoutTraySourceAndCustomTrayBackupRoundtripCleanly() {
        val source = PackRepository(folder.newFolder("tray-roundtrip-source"))
        val pack = source.createPack("Tray Roundtrip")
        source.addSticker(pack.id, byteArrayOf(1, 2), "first.webp")
        source.addSticker(pack.id, byteArrayOf(3, 4), "second.webp")
        source.setTrayImage(pack.id, byteArrayOf(9, 8), "tray.png", sourceSticker = "second.webp")

        // 1. New backup preserves traySourceSticker across export/import.
        val customArchive = File(folder.root, "custom-tray.zip")
        source.exportBackup(customArchive)
        val targetCustom = PackRepository(folder.newFolder("tray-roundtrip-target-custom"))
        assertEquals(1, targetCustom.importBackup(customArchive))
        val restoredCustom = targetCustom.getPack(pack.id)!!
        assertEquals("tray.png", restoredCustom.trayImage)
        assertEquals("second.webp", restoredCustom.traySourceSticker)

        // 2. Legacy pack.json without traySourceSticker imports cleanly with null traySourceSticker.
        val legacyDir = folder.newFolder("legacy-source")
        val legacyPackDir = File(legacyDir, pack.id).apply { mkdirs() }
        val legacyJson = File(folder.root.resolve("tray-roundtrip-source").resolve(pack.id), "pack.json")
            .readText()
            .replace(",\"traySourceSticker\":\"second.webp\"", "")
            .replace("\"traySourceSticker\":\"second.webp\",", "")
        assertFalse(legacyJson.contains("traySourceSticker"))
        File(legacyPackDir, "pack.json").writeText(legacyJson)
        File(legacyPackDir, "first.webp").writeBytes(byteArrayOf(1, 2))
        File(legacyPackDir, "second.webp").writeBytes(byteArrayOf(3, 4))
        File(legacyPackDir, "tray.png").writeBytes(byteArrayOf(9, 8))
        val legacyArchive = File(folder.root, "legacy-tray.zip")
        BackupArchive.write(legacyDir, legacyArchive)

        val targetLegacy = PackRepository(folder.newFolder("tray-roundtrip-target-legacy"))
        assertEquals(1, targetLegacy.importBackup(legacyArchive))
        val restoredLegacy = targetLegacy.getPack(pack.id)!!
        assertEquals("tray.png", restoredLegacy.trayImage)
        assertEquals(null, restoredLegacy.traySourceSticker)

        // 3. Corrupted traySourceSticker pointing to a missing sticker is rejected.
        val badArchive = File(folder.root, "bad-tray-source.zip")
        val badJson = legacyJson.replace("\"trayImage\":\"tray.png\"", "\"trayImage\":\"tray.png\",\"traySourceSticker\":\"missing.webp\"")
        ZipOutputStream(badArchive.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("packs/${pack.id}/pack.json"))
            zip.write(badJson.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("packs/${pack.id}/first.webp"))
            zip.write(byteArrayOf(1, 2))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("packs/${pack.id}/tray.png"))
            zip.write(byteArrayOf(9, 8))
            zip.closeEntry()
        }
        assertTrue(runCatching { BackupArchive.validate(badArchive, folder.root) }.isFailure)
    }

    @Test fun rejectsAnimatedWebpAndOversizedStickerInBackupArchive() {
        val packId = "pack_animcheck_1"
        val packJson = """{"id":"$packId","name":"Anim Check","author":"stikr","createdAt":1,"stickers":["s.webp"],"contentVersion":1}"""

        fun writeArchive(name: String, stickerBytes: ByteArray): File {
            val archive = File(folder.root, name)
            ZipOutputStream(archive.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("packs/$packId/pack.json"))
                zip.write(packJson.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("packs/$packId/s.webp"))
                zip.write(stickerBytes)
                zip.closeEntry()
            }
            return archive
        }

        fun syntheticVp8xWebp(flags: Int): ByteArray = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            22, 0, 0, 0,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
            'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), 'X'.code.toByte(),
            10, 0, 0, 0,
            flags.toByte(), 0, 0, 0,
            0xFF.toByte(), 0x01, 0x00,
            0xFF.toByte(), 0x01, 0x00,
        )

        // 1. Animated WebP (VP8X animation flag 0x02) is rejected gracefully.
        val animated = syntheticVp8xWebp(flags = 0x02 or 0x10)
        assertTrue(com.stikr.app.render.StickerCodec.isAnimatedWebp(animated))
        val animatedFailure = runCatching {
            BackupArchive.validate(writeArchive("animated.zip", animated), folder.root).close()
        }.exceptionOrNull()
        assertTrue(animatedFailure is IllegalArgumentException)
        assertTrue(animatedFailure!!.message!!.contains("Animated WebP"))

        // 2. Static VP8X WebP (alpha flag 0x10 only, animation bit unset) is accepted.
        val staticAlpha = syntheticVp8xWebp(flags = 0x10)
        assertFalse(com.stikr.app.render.StickerCodec.isAnimatedWebp(staticAlpha))
        BackupArchive.validate(writeArchive("static-alpha.zip", staticAlpha), folder.root).use { validated ->
            assertEquals(1, validated.packs.size)
        }

        // 3. Oversized (> 100 KB) static sticker is rejected gracefully.
        val oversized = ByteArray(com.stikr.app.render.StickerCodec.MAX_STICKER_BYTES + 1)
        val oversizedFailure = runCatching {
            BackupArchive.validate(writeArchive("oversized.zip", oversized), folder.root).close()
        }.exceptionOrNull()
        assertTrue(oversizedFailure is IllegalArgumentException)
        assertTrue(oversizedFailure!!.message!!.contains("100 KB"))
    }

    private fun sourceRepoDir(repository: PackRepository, id: String): File = folder.root.resolve("source").resolve(id)
}
