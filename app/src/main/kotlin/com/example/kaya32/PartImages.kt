@file:Suppress("DEPRECATION")

package com.example.kaya32

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * Свои изображения частей тела. Лежат во внутренней памяти приложения,
 * доступны без разрешений и переживают перезапуск.
 * Порядок показа: своё фото → гравюра из res/drawable/part_<id> → пустой слот.
 */
object PartImages {

    private const val MAX = 1600

    private fun dir(ctx: Context): File =
        File(ctx.filesDir, "part_images").apply { if (!exists()) mkdirs() }

    private fun file(ctx: Context, id: String): File = File(dir(ctx), "$id.jpg")

    fun has(ctx: Context, id: String): Boolean =
        file(ctx, id).let { it.exists() && it.length() > 0 }

    fun load(ctx: Context, id: String): Bitmap? {
        val f = file(ctx, id)
        if (!f.exists() || f.length() <= 0) return null
        return try {
            val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, b)
            if (b.outWidth <= 0) return null
            var s = 1
            while (b.outWidth / (s * 2) >= MAX && b.outHeight / (s * 2) >= MAX) s *= 2
            BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s })
        } catch (t: Throwable) { null }
    }

    /** Читает выбранное изображение, уменьшает, разворачивает по EXIF и сохраняет JPEG. */
    fun save(ctx: Context, id: String, uri: Uri): Boolean = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) false
        else {
            var s = 1
            while (bounds.outWidth / (s * 2) >= MAX && bounds.outHeight / (s * 2) >= MAX) s *= 2
            var bmp = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s })
            }
            if (bmp == null) false
            else {
                val deg = when (orientation(ctx, uri)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
                if (deg != 0f) {
                    val m = Matrix().apply { postRotate(deg) }
                    val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                    bmp.recycle()
                    bmp = rotated
                }
                val tmp = File(dir(ctx), "$id.tmp")
                FileOutputStream(tmp).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                bmp.recycle()
                val dst = file(ctx, id)
                if (dst.exists()) dst.delete()
                tmp.renameTo(dst)
            }
        }
    } catch (t: Throwable) { false }

    fun clear(ctx: Context, id: String): Boolean =
        file(ctx, id).let { !it.exists() || it.delete() }

    private fun orientation(ctx: Context, uri: Uri): Int = try {
        ctx.contentResolver.openInputStream(uri)?.use { ins ->
            ExifInterface(ins).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    } catch (t: Throwable) { ExifInterface.ORIENTATION_NORMAL }
}