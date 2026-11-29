package com.stikr.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageLoaderTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun horizontallyMirroredExifPhotoIsFlipped() {
        val bitmap = Bitmap.createBitmap(80, 40, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        for (y in 0 until bitmap.height) {
            for (x in bitmap.width / 2 until bitmap.width) bitmap.setPixel(x, y, Color.BLUE)
        }
        val photo = photoUri(bitmap, ExifInterface.ORIENTATION_FLIP_HORIZONTAL)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val loaded = requireNotNull(ImageLoader.load(context, photo))

        val left = loaded.getPixel(10, 10)
        val right = loaded.getPixel(70, 10)
        assertTrue(Color.blue(left) > Color.red(left))
        assertTrue(Color.red(right) > Color.blue(right))
    }

    @Test fun rotatedPhotoFitsWithinRequestedDimension() {
        val bitmap = Bitmap.createBitmap(120, 60, Bitmap.Config.ARGB_8888)
        val photo = photoUri(bitmap, ExifInterface.ORIENTATION_ROTATE_90)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val loaded = requireNotNull(ImageLoader.load(context, photo, maxDimension = 100))

        assertEquals(50, loaded.width)
        assertEquals(100, loaded.height)
    }

    private fun photoUri(bitmap: Bitmap, orientation: Int): Uri {
        val file = folder.newFile("photo.jpg")
        file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
            saveAttributes()
        }
        return Uri.fromFile(file)
    }
}
