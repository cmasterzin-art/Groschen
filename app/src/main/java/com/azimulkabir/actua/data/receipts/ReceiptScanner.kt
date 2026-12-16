package com.azimulkabir.actua.data.receipts

import android.graphics.Bitmap
import android.net.Uri

/** One line of recognized text with where it sits on the image (pixels, origin top left). */
data class RecognizedLine(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * Reads the text on a receipt photo, on the device only. Shared code depends on this interface; the
 * ML Kit implementation lives in the `playstore` flavor (see `createReceiptScanner`).
 */
interface ReceiptScanner {
    /** A fresh content address the camera app can write one photo to. The photo is deleted by [discard]. */
    fun newCaptureUri(): Uri

    /** The recognized lines of [image], or an empty list when there is no text. Throws when the image cannot be read. */
    suspend fun recognize(image: Uri): List<RecognizedLine>

    /** Recognizes an already decoded, upright bitmap without taking ownership of it. */
    suspend fun recognize(bitmap: Bitmap): List<RecognizedLine>

    /** Deletes a photo made for [newCaptureUri]; a no-op for an image the user picked. */
    fun discard(image: Uri)
}
