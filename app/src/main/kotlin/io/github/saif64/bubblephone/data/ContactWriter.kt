package io.github.saif64.bubblephone.data

import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.AggregationExceptions
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A number or an address and its kind. [type] is a Phone or Email TYPE; [dataId] is its row, null until saved. */
data class Labelled(
    val value: String,
    val type: Int,
    val label: String? = null,
    val dataId: Long? = null,
)

/** Where a contact is kept. A null [type] is the phone itself. */
data class ContactAccount(
    val type: String?,
    val name: String?,
)

/**
 * What the editor shows and saves. [contactId] is null for someone new; [rawContactId] is the
 * writable part of the contact that gets the name and anything added, null when there is none yet.
 */
data class ContactDraft(
    val contactId: Long? = null,
    val rawContactId: Long? = null,
    val name: String = "",
    val numbers: List<Labelled> = emptyList(),
    val emails: List<Labelled> = emptyList(),
    val photoUri: String? = null,
    val account: ContactAccount = ContactAccount(null, null),
    /** Every writable part, so a number or address on any of them can be changed or removed. */
    val writableRaws: List<Long> = emptyList(),
)

/** A new photo to save, or the old one taken off. */
sealed interface PhotoChange {
    data object None : PhotoChange

    data object Remove : PhotoChange

    class Set(
        val jpeg: ByteArray,
        /** The same picture larger and uncut, kept for the full-screen Poster. */
        val poster: ByteArray? = null,
    ) : PhotoChange
}

/** Reads and writes one contact through Android's contacts store (ADR-007). */
class ContactWriter(
    private val context: Context,
) {
    private val resolver: ContentResolver get() = context.contentResolver

    /** Account types whose contacts can't be changed: a sync adapter that never uploads, such as a messenger's. */
    private val readOnlyTypes: Set<String> by lazy {
        val adapters = ContentResolver.getSyncAdapterTypes().filter { it.authority == ContactsContract.AUTHORITY }
        val uploading = adapters.filter { it.supportsUploading() }.map { it.accountType }.toSet()
        adapters.map { it.accountType }.filter { it !in uploading }.toSet()
    }

    private fun writable(type: String?) = type == null || type !in readOnlyTypes

    /** The account most of the phone's contacts are in, so a new one syncs with them. */
    fun defaultAccount(): ContactAccount {
        val counts = HashMap<ContactAccount, Int>()
        resolver
            .query(
                RawContacts.CONTENT_URI,
                arrayOf(RawContacts.ACCOUNT_TYPE, RawContacts.ACCOUNT_NAME),
                "${RawContacts.DELETED} = 0",
                null,
                null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val account = ContactAccount(c.getString(0), c.getString(1))
                    if (writable(account.type)) counts[account] = (counts[account] ?: 0) + 1
                }
            }
        // Ties go to an account that syncs, so the contact isn't only on this phone.
        return counts.entries.maxWithOrNull(compareBy({ it.value }, { it.key.type != null }))?.key ?: ContactAccount(null, null)
    }

    /** The contact as the editor shows it, or null when it is gone. */
    fun load(contactId: Long): ContactDraft? {
        var name = ""
        var photo: String? = null
        resolver
            .query(
                ContentUris.withAppendedId(Contacts.CONTENT_URI, contactId),
                arrayOf(Contacts.DISPLAY_NAME_PRIMARY, Contacts.PHOTO_URI),
                null,
                null,
                null,
            )?.use { c ->
                if (!c.moveToFirst()) return null
                name = c.getString(0).orEmpty()
                photo = c.getString(1)
            } ?: return null

        val raws = ArrayList<Pair<Long, ContactAccount>>()
        resolver
            .query(
                RawContacts.CONTENT_URI,
                arrayOf(RawContacts._ID, RawContacts.ACCOUNT_TYPE, RawContacts.ACCOUNT_NAME),
                "${RawContacts.CONTACT_ID} = ? AND ${RawContacts.DELETED} = 0",
                arrayOf("$contactId"),
                null,
            )?.use { c -> while (c.moveToNext()) raws += c.getLong(0) to ContactAccount(c.getString(1), c.getString(2)) }
        val writableRaws = raws.filter { writable(it.second.type) }

        val numbers = ArrayList<Labelled>()
        val emails = ArrayList<Labelled>()
        var nameRaw: Long? = null
        if (writableRaws.isNotEmpty()) {
            val ids = writableRaws.joinToString(",") { "${it.first}" }
            resolver
                .query(
                    Data.CONTENT_URI,
                    arrayOf(Data._ID, Data.RAW_CONTACT_ID, Data.MIMETYPE, Data.DATA1, Data.DATA2, Data.DATA3),
                    "${Data.RAW_CONTACT_ID} IN ($ids) AND ${Data.MIMETYPE} IN (?, ?, ?)",
                    arrayOf(StructuredName.CONTENT_ITEM_TYPE, Phone.CONTENT_ITEM_TYPE, Email.CONTENT_ITEM_TYPE),
                    "${Data.IS_PRIMARY} DESC, ${Data._ID}",
                )?.use { c ->
                    while (c.moveToNext()) {
                        val value = c.getString(3) ?: continue
                        val row = Labelled(value, if (c.isNull(4)) 0 else c.getInt(4), c.getString(5), c.getLong(0))
                        when (c.getString(2)) {
                            StructuredName.CONTENT_ITEM_TYPE -> if (nameRaw == null) nameRaw = c.getLong(1)
                            Phone.CONTENT_ITEM_TYPE -> if (numbers.none { numberKey(it.value) == numberKey(value) }) numbers += row
                            Email.CONTENT_ITEM_TYPE -> if (emails.none { it.value.equals(value, ignoreCase = true) }) emails += row
                        }
                    }
                }
        }
        // The name goes where it is already written; anything new goes there too.
        val main = writableRaws.firstOrNull { it.first == nameRaw } ?: writableRaws.firstOrNull()
        return ContactDraft(
            contactId = contactId,
            rawContactId = main?.first,
            name = name,
            numbers = numbers,
            emails = emails,
            photoUri = photo,
            account = main?.second ?: defaultAccount(),
            writableRaws = writableRaws.map { it.first },
        )
    }

    /**
     * Saves [draft] in one batch, so nothing is half written. [before] is what was loaded, to find rows taken off.
     * Returns the contact's lookup URI, or null when the store refused.
     */
    fun save(
        before: ContactDraft?,
        draft: ContactDraft,
        photo: PhotoChange,
    ): Uri? {
        val ops = ArrayList<ContentProviderOperation>()
        val raw = draft.rawContactId

        // A new raw contact is the first operation, and later ones point back to it.
        fun ContentProviderOperation.Builder.toRaw(): ContentProviderOperation.Builder =
            if (raw != null) withValue(Data.RAW_CONTACT_ID, raw) else withValueBackReference(Data.RAW_CONTACT_ID, 0)

        if (raw == null) {
            ops +=
                ContentProviderOperation
                    .newInsert(RawContacts.CONTENT_URI)
                    .withValue(RawContacts.ACCOUNT_TYPE, draft.account.type)
                    .withValue(RawContacts.ACCOUNT_NAME, draft.account.name)
                    .build()
            // A contact with only read-only parts: keep the new part with them.
            val other = draft.contactId?.let(::anyRawOf)
            if (other != null) {
                ops +=
                    ContentProviderOperation
                        .newUpdate(AggregationExceptions.CONTENT_URI)
                        .withValue(AggregationExceptions.TYPE, AggregationExceptions.TYPE_KEEP_TOGETHER)
                        .withValue(AggregationExceptions.RAW_CONTACT_ID1, other)
                        .withValueBackReference(AggregationExceptions.RAW_CONTACT_ID2, 0)
                        .build()
            }
        }

        if (raw == null || before == null || before.name != draft.name) {
            if (raw != null) {
                ops +=
                    ContentProviderOperation
                        .newDelete(Data.CONTENT_URI)
                        .withSelection(
                            "${Data.RAW_CONTACT_ID} = ? AND ${Data.MIMETYPE} = ?",
                            arrayOf("$raw", StructuredName.CONTENT_ITEM_TYPE),
                        ).build()
            }
            if (draft.name.isNotBlank()) {
                ops +=
                    ContentProviderOperation
                        .newInsert(Data.CONTENT_URI)
                        .toRaw()
                        .withValue(Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE)
                        .withValue(StructuredName.DISPLAY_NAME, draft.name.trim())
                        .build()
            }
        }

        rows(ops, before?.numbers.orEmpty(), draft.numbers, Phone.CONTENT_ITEM_TYPE) { it.toRaw() }
        rows(ops, before?.emails.orEmpty(), draft.emails, Email.CONTENT_ITEM_TYPE) { it.toRaw() }

        if (photo is PhotoChange.Remove) {
            val raws = draft.writableRaws.ifEmpty { listOfNotNull(raw) }
            if (raws.isNotEmpty()) {
                ops +=
                    ContentProviderOperation
                        .newDelete(Data.CONTENT_URI)
                        .withSelection(
                            "${Data.RAW_CONTACT_ID} IN (${raws.joinToString(",")}) AND ${Data.MIMETYPE} = ?",
                            arrayOf(Photo.CONTENT_ITEM_TYPE),
                        ).build()
            }
        }

        val results =
            try {
                resolver.applyBatch(ContactsContract.AUTHORITY, ops)
            } catch (e: Exception) {
                return null
            }
        val savedRaw = raw ?: results.firstOrNull()?.uri?.let(ContentUris::parseId) ?: return null
        val wrote = photo is PhotoChange.Set && writePhoto(savedRaw, photo.jpeg)
        val contactId = contactOf(savedRaw) ?: return null
        when {
            photo is PhotoChange.Remove -> {
                Posters.forget(context, contactId)
            }

            wrote && photo is PhotoChange.Set -> {
                val big = photo.poster
                val fileId = photoFileOf(contactId)
                if (big != null && fileId != null) Posters.save(context, contactId, fileId, big) else Posters.forget(context, contactId)
            }
        }
        return Contacts.getLookupUri(resolver, ContentUris.withAppendedId(Contacts.CONTENT_URI, contactId))
    }

    /** True when the photo was written. */
    fun writePhoto(
        raw: Long,
        jpeg: ByteArray,
    ): Boolean {
        val uri = Uri.withAppendedPath(ContentUris.withAppendedId(RawContacts.CONTENT_URI, raw), RawContacts.DisplayPhoto.CONTENT_DIRECTORY)
        return runCatching {
            resolver.openAssetFileDescriptor(uri, "rw")?.use { fd -> fd.createOutputStream().use { it.write(jpeg) } } != null
        }.getOrDefault(false)
    }

    /** Deletes, updates and inserts so the rows of [mime] become [after]. Blank values are dropped. */
    private fun rows(
        ops: MutableList<ContentProviderOperation>,
        before: List<Labelled>,
        after: List<Labelled>,
        mime: String,
        toRaw: (ContentProviderOperation.Builder) -> ContentProviderOperation.Builder,
    ) {
        val kept = after.filter { it.value.isNotBlank() }
        val keptIds = kept.mapNotNullTo(HashSet()) { it.dataId }
        for (gone in before) {
            val id = gone.dataId ?: continue
            if (id !in keptIds) ops += ContentProviderOperation.newDelete(ContentUris.withAppendedId(Data.CONTENT_URI, id)).build()
        }
        val old = before.associateBy { it.dataId }
        for (row in kept) {
            val id = row.dataId
            if (id != null && old[id] == row) continue
            val builder =
                if (id != null) {
                    ContentProviderOperation.newUpdate(ContentUris.withAppendedId(Data.CONTENT_URI, id))
                } else {
                    toRaw(ContentProviderOperation.newInsert(Data.CONTENT_URI)).withValue(Data.MIMETYPE, mime)
                }
            ops +=
                builder
                    .withValue(Data.DATA1, row.value.trim())
                    .withValue(Data.DATA2, row.type)
                    .withValue(Data.DATA3, row.label)
                    .build()
        }
    }

    private fun anyRawOf(contactId: Long): Long? =
        resolver
            .query(
                RawContacts.CONTENT_URI,
                arrayOf(RawContacts._ID),
                "${RawContacts.CONTACT_ID} = ? AND ${RawContacts.DELETED} = 0",
                arrayOf("$contactId"),
                null,
            )?.use { c -> if (c.moveToFirst()) c.getLong(0) else null }

    /** The id of the full-size photo file Android keeps for [contactId], once a photo is written. */
    private fun photoFileOf(contactId: Long): Long? =
        runCatching {
            resolver
                .query(ContentUris.withAppendedId(Contacts.CONTENT_URI, contactId), arrayOf(Contacts.PHOTO_FILE_ID), null, null, null)
                ?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null }
        }.getOrNull()

    private fun contactOf(raw: Long): Long? =
        resolver
            .query(ContentUris.withAppendedId(RawContacts.CONTENT_URI, raw), arrayOf(RawContacts.CONTACT_ID), null, null, null)
            ?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null }

    /** The contact [uri] points to: a contact, a lookup URI or a raw contact. Null when there is none. */
    fun contactIdOf(uri: Uri): Long? =
        runCatching {
            when {
                uri.toString().startsWith(RawContacts.CONTENT_URI.toString()) -> contactOf(ContentUris.parseId(uri))
                else -> Contacts.lookupContact(resolver, uri)?.let(ContentUris::parseId) ?: ContentUris.parseId(uri).takeIf { it > 0 }
            }
        }.getOrNull()

    /** Deletes the contact at [uri], a lookup URI from [save]. Used to undo a save straight after it. */
    fun delete(uri: Uri): Boolean = runCatching { resolver.delete(uri, null, null) > 0 }.getOrDefault(false)

    /** The saved contact with this number, if there is one. */
    fun contactWithNumber(number: String): Long? =
        runCatching {
            resolver
                .query(
                    Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
                    arrayOf(ContactsContract.PhoneLookup.CONTACT_ID),
                    null,
                    null,
                    null,
                )?.use { c -> if (c.moveToFirst()) c.getLong(0) else null }
        }.getOrNull()

    /** The picture at [uri] as a square JPEG, at most [MAX_PHOTO] px, or null when it can't be read. */
    fun photoFrom(uri: Uri): ByteArray? =
        runCatching {
            val bitmap =
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                    val side = min(info.size.width, info.size.height)
                    val scale = min(1f, MAX_PHOTO.toFloat() / side)
                    decoder.setTargetSize(
                        max(1, (info.size.width * scale).roundToInt()),
                        max(1, (info.size.height * scale).roundToInt()),
                    )
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            val side = min(bitmap.width, bitmap.height)
            val square = Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
            ByteArrayOutputStream().use { out ->
                square.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.toByteArray()
            }
        }.getOrNull()

    /** True when [contactId]'s saved large photo can fill the call screen. */
    fun posterFills(contactId: Long): Boolean = Posters.fillsScreen(context, contactId)

    /** True when this large copy, as [posterFrom] made it, can fill the call screen. */
    fun posterFills(jpeg: ByteArray): Boolean {
        val b =
            android.graphics.BitmapFactory
                .Options()
                .apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, b)
        return Posters.fillsScreen(b.outWidth, b.outHeight)
    }

    /** The picture at [uri] uncut, at most [MAX_POSTER] px on its long side, for the full-screen Poster. */
    fun posterFrom(uri: Uri): ByteArray? =
        runCatching {
            val bitmap =
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                    val side = max(info.size.width, info.size.height)
                    val scale = min(1f, MAX_POSTER.toFloat() / side)
                    decoder.setTargetSize(
                        max(1, (info.size.width * scale).roundToInt()),
                        max(1, (info.size.height * scale).roundToInt()),
                    )
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.toByteArray()
            }
        }.getOrNull()

    companion object {
        private const val MAX_PHOTO = 720

        /** Tall enough to fill a 2576 px phone screen almost 1:1 (1.4.2), small enough to decode quickly. */
        const val MAX_POSTER = 2560
        private const val JPEG_QUALITY = 90
    }
}
