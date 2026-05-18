package com.snackcenter.pos.upi

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.WriterException
import java.net.URLEncoder

object UpiQrHelper {

    private const val TAG = "UpiQrHelper"

    /**
     * Builds a standard Indian UPI payment deep-link URI and renders it as a Bitmap.
     * Schema: upi://pay?pa=vpa@bank&pn=Name&am=Amount&cu=INR&tn=Order
     */
    fun generateUpiQr(
        upiId: String,
        shopName: String,
        amount: Double,
        sizePx: Int = 512
    ): Bitmap? {
        if (upiId.isEmpty()) {
            Log.e(TAG, "UPI VPA address is empty")
            return null
        }

        return try {
            // Encode the shop name for URI safety
            val encodedShopName = URLEncoder.encode(shopName, "UTF-8")
            
            // Construct deep-link. am specifies transaction value, cu is currency (INR), tn is description
            val upiUri = "upi://pay?pa=$upiId&pn=$encodedShopName&am=${String.format("%.2f", amount)}&cu=INR&tn=SnackFastPOS"
            
            Log.d(TAG, "Generated UPI Deep Link URI: $upiUri")
            
            generateQrCodeBitmap(upiUri, sizePx)
        } catch (e: Exception) {
            Log.e(TAG, "Error encoding UPI parameters", e)
            null
        }
    }

    /**
     * Internal utility using ZXing multi-format writer to generate standard QR code grid.
     */
    private fun generateQrCodeBitmap(content: String, sizePx: Int): Bitmap? {
        val writer = MultiFormatWriter()
        return try {
            val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)

            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }

            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
            bitmap
        } catch (e: WriterException) {
            Log.e(TAG, "ZXing writer failed to encode content", e)
            null
        }
    }
}
