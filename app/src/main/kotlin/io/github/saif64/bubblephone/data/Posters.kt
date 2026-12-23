package io.github.saif64.bubblephone.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Large copies of contact photos set in bubblePhone, for the full-screen Poster.
 *
 * Android keeps a contact's photo at most 720 px square, which goes soft when it fills a whole screen. When you set a
 * photo here, the picture you picked is also kept in the app's own storage, up to [ContactWriter.MAX_POSTER] px on its
 * long side and not cut to a square. Each copy is named after the contact and the photo file Android made for it, so a
 * photo changed in another app is never shown with the old copy (ADR-014).
 */
object Posters {
    private fun dir(context: Context) = File(context.filesDir, "posters")

    private fun file(
        context: Context,
        contactId: Long,
        photoFileId: Long,
    ) = File(dir(context), "$contactId-$photoFileId.jpg")

    /** Keeps [jpeg] as the Poster copy of this photo, and drops any older copy of the contact's. */
    fun save(
        context: Context,
        contactId: Long,
        photoFileId: Long,
        jpeg: ByteArray,
    ) {
        runCatching {
            forget(context, contactId)
            dir(context).mkdirs()
            file(context, contactId, photoFileId).writeBytes(jpeg)
        }
    }

    /** Drops every copy kept for [contactId]. */
    fun forget(
        context: Context,
        contactId: Long,
    ) {
        dir(context).listFiles { f -> f.name.startsWith("$contactId-") }?.forEach { it.delete() }
    }

    /** The large copy of this exact photo, or null when there is none. */
    fun uriFor(
        context: Context,
        contactId: Long,
        photoFileId: Long,
    ): String? = file(context, contactId, photoFileId).takeIf { it.isFile }?.let { Uri.fromFile(it).toString() }

    /** True when a [width] x [height] picture can fill this phone's screen without going soft (at most 1.6x). */
    fun fillsScreen(
        width: Int,
        height: Int,
    ): Boolean {
        if (width <= 0 || height <= 0) return false
        val m =
            android.content.res.Resources
                .getSystem()
                .displayMetrics
        val sw = min(m.widthPixels, m.heightPixels)
        val sh = max(m.widthPixels, m.heightPixels)
        return max(sw / width.toFloat(), sh / height.toFloat()) <= FILL_ENLARGE
    }

    /** The saved large copy for [contactId]'s photo fills the screen. */
    fun fillsScreen(
        context: Context,
        contactId: Long,
    ): Boolean =
        dir(context).listFiles { f -> f.name.startsWith("$contactId-") }?.any { f ->
            val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, b)
            fillsScreen(b.outWidth, b.outHeight)
        } == true

    private const val FILL_ENLARGE = 1.6f
}
