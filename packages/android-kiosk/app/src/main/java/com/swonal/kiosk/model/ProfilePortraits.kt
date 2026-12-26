package com.swonal.kiosk.model

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A console-local thumbnail. Never persist an external URI or the full original. */
class ProfilePortraits(context: Context) {
    private val app = context.applicationContext
    fun file(id: String): File {
        val key = java.util.UUID.nameUUIDFromBytes(id.toByteArray()).toString()
        return File(app.noBackupFilesDir, "portrait-$key.jpg")
    }

    suspend fun read(uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        require(uri.scheme == "content")
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        app.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        require(options.outWidth > 0 && options.outHeight > 0)
        options.inJustDecodeBounds = false
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 1024) options.inSampleSize *= 2
        val image = requireNotNull(app.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) })
        val side = minOf(image.width, image.height)
        val crop = Bitmap.createBitmap(image, (image.width-side)/2, (image.height-side)/2, side, side)
        Bitmap.createScaledBitmap(crop, 384, 384, true)
    }

    suspend fun save(id: String, bitmap: Bitmap?) = withContext(Dispatchers.IO) {
        val target = AtomicFile(file(id))
        if (bitmap == null) return@withContext target.delete()
        val output = target.startWrite()
        try {
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 86, output))
            target.finishWrite(output)
        } catch (e: Exception) {
            target.failWrite(output)
            throw e
        }
    }
}
