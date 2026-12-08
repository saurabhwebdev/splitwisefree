package com.tabby.app.core

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrReaderTest {
    /** A camera frame's brightness plane with the QR drawn in the middle of a larger grey picture. */
    private fun frame(text: String, w: Int = 640, h: Int = 480, qr: Int = 300): ByteArray {
        val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, qr, qr)
        val px = ByteArray(w * h) { 170.toByte() }
        val x0 = (w - qr) / 2; val y0 = (h - qr) / 2
        for (y in 0 until qr) for (x in 0 until qr) px[(y0 + y) * w + x0 + x] = if (m[x, y]) 20 else 235.toByte()
        return px
    }

    @Test fun `reads a Tabby invite from a camera frame`() {
        val link = "https://tabby.app/j#g_abc123.k_secret.Goa%20trip"
        assertEquals(link, QrReader.read(frame(link), 640, 480))
    }

    @Test fun `returns nothing when there is no QR in view`() =
        assertNull(QrReader.read(ByteArray(640 * 480) { 128.toByte() }, 640, 480))
}
