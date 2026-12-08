package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.example.R
import com.example.data.model.CompanyProfile
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrCodeGenerator {

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? = runCatching {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1
        )
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (bitMatrix[x, y]) Color.parseColor("#181554") else Color.WHITE
            }
        }
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }.getOrNull()

    fun generateBankQrBitmap(
        profile: CompanyProfile,
        amountInr: Double? = null,
        note: String = "Super Service Payment",
        sizePx: Int = 512
    ): Bitmap? = generateQrBitmap(profile.buildBankQrUri(amountInr, note), sizePx)

    /**
     * Draws the official Authorized Signatory (uploaded Proprietor Seal & Sign reference image)
     * and Company Round Stamp at the end of a Letter, Notice, or Quotation PDF:
     * - "one"  -> Proprietor Seal & Sign reference image (seal_and_sign.jpg)
     * - "two"  -> Company Round Stamp (round_stamp.jpg)
     * - "both" -> Proprietor Seal & Sign reference image + Company Round Stamp side-by-side
     * - "none" -> Shows Proprietor Seal & Sign reference image if includeSeal is enabled
     */
    fun drawCompanySealAndReferences(
        context: Context,
        canvas: Canvas,
        startY: Float,
        includeSeal: Boolean,
        referenceImageMode: String,
        stampSizePercent: Int = 100
    ): Float {
        var y = startY
        val showSign = referenceImageMode == "one" ||
            referenceImageMode == "both" ||
            (includeSeal && referenceImageMode == "none")
        val showRound = referenceImageMode == "two" || referenceImageMode == "both"

        if (!showSign && !showRound) return y

        val scale = stampSizePercent.coerceIn(50, 160) / 100f

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231F6E")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8f
        }

        val heading = when {
            showSign && showRound -> "AUTHORIZED SIGNATORY & COMPANY SEAL"
            showSign -> "AUTHORIZED SIGNATORY (PROPRIETOR SEAL & SIGN)"
            else -> "COMPANY SEAL"
        }
        canvas.drawText(heading, 36f, y, navyPaint)
        y += 8f

        var xOffset = 36
        var maxDrawnHeight = 0
        if (showSign) {
            val bmp1 = BitmapFactory.decodeResource(context.resources, R.drawable.seal_and_sign)
            if (bmp1 != null) {
                val aspect = (bmp1.width.toFloat() / bmp1.height.coerceAtLeast(1).toFloat()).coerceIn(2.0f, 3.6f)
                val targetHeight = (46f * scale).toInt().coerceAtLeast(22)
                val targetWidth = (targetHeight * aspect).toInt().coerceAtLeast(64)
                val dest1 = Rect(xOffset, y.toInt(), xOffset + targetWidth, y.toInt() + targetHeight)
                canvas.drawBitmap(bmp1, null, dest1, null)
                xOffset += targetWidth + (16f * scale).toInt().coerceAtLeast(10)
                maxDrawnHeight = maxOf(maxDrawnHeight, targetHeight)
            }
        }

        if (showRound) {
            val bmp2 = BitmapFactory.decodeResource(context.resources, R.drawable.round_stamp)
            if (bmp2 != null) {
                val aspect2 = (bmp2.width.toFloat() / bmp2.height.coerceAtLeast(1).toFloat()).coerceIn(0.8f, 1.8f)
                val targetHeight2 = (50f * scale).toInt().coerceAtLeast(24)
                val targetWidth2 = (targetHeight2 * aspect2).toInt().coerceAtLeast(28)
                val dest2 = Rect(xOffset, y.toInt(), xOffset + targetWidth2, y.toInt() + targetHeight2)
                canvas.drawBitmap(bmp2, null, dest2, null)
                maxDrawnHeight = maxOf(maxDrawnHeight, targetHeight2)
            }
        }

        y += (maxDrawnHeight.takeIf { it > 0 } ?: 46) + 12f
        canvas.drawText(
            "Issued under official authority of Super Service • 2/H/26, Bipra Das Street, Kolkata-700009",
            36f,
            y,
            mutedPaint
        )
        return y + 12f
    }
}
