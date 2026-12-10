package com.nexusflow.flowplay.core.qr

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Gera QR Codes com ZXing (sem dependência de rede). */
object QrCodeGenerator {

    fun encode(
        data: String,
        sizePx: Int = 512,
        foreground: Int = AndroidColor.BLACK,
        background: Int = AndroidColor.WHITE,
    ): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val matrix = QRCodeWriter().encode(data, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val w = matrix.width
        val h = matrix.height
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) pixels[row + x] = if (matrix[x, y]) foreground else background
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }
}

/**
 * QR Code grande e escaneável a ~3 m de distância: fundo branco, quiet zone e
 * FilterQuality.None para não borrar os módulos ao escalar.
 */
@Composable
fun QrCodeImage(
    data: String,
    modifier: Modifier = Modifier,
    sizePx: Int = 512,
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, data, sizePx) {
        value = withContext(Dispatchers.Default) { QrCodeGenerator.encode(data, sizePx).asImageBitmap() }
    }
    Box(
        modifier
            .background(Color.White, RoundedCornerShape(12.dp))
            .padding(8.dp),
    ) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = "QR Code do programa de parceiros",
                filterQuality = FilterQuality.None,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
