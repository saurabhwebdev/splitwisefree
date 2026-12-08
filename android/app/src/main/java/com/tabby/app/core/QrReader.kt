package com.tabby.app.core

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/** Finds a QR code in a camera frame's brightness (Y) plane. */
object QrReader {
    private val hints = mapOf(DecodeHintType.TRY_HARDER to true)

    fun read(luma: ByteArray, width: Int, height: Int): String? = runCatching {
        val src = PlanarYUVLuminanceSource(luma, width, height, 0, 0, width, height, false)
        QRCodeReader().decode(BinaryBitmap(HybridBinarizer(src)), hints).text
    }.getOrNull()
}
