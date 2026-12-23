package io.github.saif64.bubblephone.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.PhoneLookup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class ContactInfo(
    val name: String? = null,
    val thumbnailUri: String? = null,
    /** The full-size photo. Null when the contact only has a thumbnail, which is never stretched. */
    val photoUri: String? = null,
    /** The key of their first number, under which this app keeps what belongs to them. */
    val person: String? = null,
    /** A ringtone chosen in the contact itself. */
    val ringtone: String? = null,
    /** What kind of number rang, in the phone's words: "Mobile", "Work". */
    val kind: String? = null,
    /** A larger copy of the same photo, kept when it was set in bubblePhone, for the full-screen Poster. */
    val posterUri: String? = null,
    /** The birthday on their contact card, as the phone stores it ("1997-12-18" or "--12-18"). */
    val birthday: String? = null,
)

/** Resolves phone numbers to contact names and photos. Falls back to the raw number without contacts permission. */
class ContactLookup(
    private val context: Context,
) {
    private val resolver = context.contentResolver
    private val cache = ConcurrentHashMap<String, ContactInfo>()
    private val changed = MutableStateFlow(0)

    /** Bumped whenever looked-up names and photos are dropped, so lists showing them can reload. */
    val version: StateFlow<Int> = changed

    private val watching = AtomicBoolean(false)
    private val observer =
        object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) = clear()
        }

    /** Waits for the permission: the contacts provider refuses observers without it. */
    fun watch() {
        if (hasPermission() && watching.compareAndSet(false, true)) resolver.registerContentObserver(Contacts.CONTENT_URI, true, observer)
    }

    fun find(number: String): ContactInfo {
        if (number.isBlank() || !hasPermission()) return ContactInfo()
        watch()
        return cache[number] ?: query(number)?.also { cache[number] = it } ?: ContactInfo()
    }

    fun clear() {
        cache.clear()
        changed.update { it + 1 }
    }

    private fun hasPermission() = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    /** Null when the contacts provider failed: a call must still ring and show its number. */
    private fun query(number: String): ContactInfo? {
        val uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        val projection =
            arrayOf(
                PhoneLookup.DISPLAY_NAME,
                PhoneLookup.PHOTO_THUMBNAIL_URI,
                PhoneLookup.PHOTO_URI,
                PhoneLookup.PHOTO_FILE_ID,
                PhoneLookup.CONTACT_ID,
                PhoneLookup.CUSTOM_RINGTONE,
                PhoneLookup.TYPE,
                PhoneLookup.LABEL,
            )
        return try {
            resolver.query(uri, projection, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return ContactInfo()
                ContactInfo(
                    name = c.getString(0),
                    thumbnailUri = c.getString(1),
                    photoUri = if (c.isNull(3)) null else c.getString(2),
                    person = firstNumber(c.getLong(4))?.let(::numberKey),
                    ringtone = c.getString(5),
                    kind = if (c.isNull(6)) null else Phone.getTypeLabel(context.resources, c.getInt(6), c.getString(7)).toString(),
                    posterUri = if (c.isNull(3)) null else Posters.uriFor(context, c.getLong(4), c.getLong(3)),
                    birthday = birthdayOf(c.getLong(4)),
                )
            }
        } catch (e: RuntimeException) {
            null
        }
    }

    /** One small query, kept with the rest in the cache: the birthday on the contact card, if any. */
    private fun birthdayOf(contactId: Long): String? =
        resolver
            .query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Event.START_DATE),
                "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ? AND " +
                    "${ContactsContract.CommonDataKinds.Event.TYPE} = ?",
                arrayOf(
                    "$contactId",
                    ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE,
                    ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY
                        .toString(),
                ),
                null,
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

    /** In the same order as [io.github.saif64.bubblephone.data.Contacts] lists them. */
    private fun firstNumber(contactId: Long): String? =
        resolver
            .query(Phone.CONTENT_URI, arrayOf(Phone.NUMBER), "${Phone.CONTACT_ID} = ?", arrayOf("$contactId"), Phone._ID)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
}
