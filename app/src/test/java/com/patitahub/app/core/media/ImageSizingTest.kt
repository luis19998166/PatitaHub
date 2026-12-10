package com.patitahub.app.core.media

import androidx.exifinterface.media.ExifInterface
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageSizingTest {

    @Test
    fun `inSampleSize no baja el lado mayor de 1600`() {
        assertEquals(1, ImageSizing.inSampleSize(1600, 1200))
        assertEquals(1, ImageSizing.inSampleSize(3199, 2000))
        assertEquals(2, ImageSizing.inSampleSize(3200, 2400))
        assertEquals(2, ImageSizing.inSampleSize(4000, 3000)) // 12 MP -> 2000 px
        assertEquals(4, ImageSizing.inSampleSize(6400, 4800))
        assertEquals(1, ImageSizing.inSampleSize(800, 600))
    }

    @Test
    fun `scaledSize mantiene proporcion y respeta el maximo`() {
        assertEquals(1600 to 1200, ImageSizing.scaledSize(2000, 1500))
        assertEquals(900 to 1600, ImageSizing.scaledSize(1800, 3200))
        assertEquals(800 to 600, ImageSizing.scaledSize(800, 600))
        assertEquals(1600 to 1, ImageSizing.scaledSize(10000, 2))
    }

    @Test
    fun `rotacion segun EXIF`() {
        assertEquals(0, ImageSizing.rotationDegrees(ExifInterface.ORIENTATION_NORMAL))
        assertEquals(90, ImageSizing.rotationDegrees(ExifInterface.ORIENTATION_ROTATE_90))
        assertEquals(180, ImageSizing.rotationDegrees(ExifInterface.ORIENTATION_ROTATE_180))
        assertEquals(270, ImageSizing.rotationDegrees(ExifInterface.ORIENTATION_ROTATE_270))
        assertEquals(0, ImageSizing.rotationDegrees(ExifInterface.ORIENTATION_UNDEFINED))
    }
}
