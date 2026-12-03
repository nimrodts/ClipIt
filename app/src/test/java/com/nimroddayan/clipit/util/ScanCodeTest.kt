package com.nimroddayan.clipit.util

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScanCodeTest {
    /** Reads the drawn code back, as a scanner would. */
    private fun read(matrix: BitMatrix): String {
        val pixels = IntArray(matrix.width * matrix.height) { if (matrix[it % matrix.width, it / matrix.width]) 0xFF000000.toInt() else -1 }
        val image = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(matrix.width, matrix.height, pixels)))
        return MultiFormatReader().decode(image, mapOf(DecodeHintType.TRY_HARDER to true)).text
    }

    private fun qr(value: String) = read(scanMatrix(scanValue(value), BarcodeFormat.QR_CODE, 480, 480)!!)

    private fun barcode(value: String) = scanMatrix(scanValue(value), BarcodeFormat.CODE_128, 720, 160)

    @Test
    fun `symbols in a code are scanned as they are saved`() {
        for (code in listOf("12345-678", "AB*12\$3", "a~b@c!d", "x,y;z(1)")) {
            assertEquals(code, qr(code))
            assertEquals(code, read(barcode(code)!!))
        }
    }

    @Test
    fun `a link keeps every character`() {
        val link = "https://shop.example/~me/@card?x=1,2&y=(3)!"
        assertEquals(link, qr(link))
    }

    @Test
    fun `spaces between digits and invisible marks are not part of the code`() {
        assertEquals("123456789012", qr("1234 5678 9012"))
        assertEquals("1234", read(barcode("‏1234‎")!!))
    }

    @Test
    fun `a Hebrew code has a QR code but no barcode`() {
        assertEquals("מתנה123", qr("מתנה123"))
        assertNull(barcode("מתנה123"))
    }

    @Test
    fun `a code too long for a barcode has none`() = assertNull(barcode("1".repeat(41)))
}
