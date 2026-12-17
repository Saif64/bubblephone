package io.github.saif64.bubblephone.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Data

/** One person in the phone's contacts, with every number they have. */
data class Contact(
    val id: Long,
    val lookupKey: String,
    val name: String,
    val numbers: List<String>,
    val thumbnailUri: String? = null,
    /** The full-size photo, if there is one. */
    val photoUri: String? = null,
    val starred: Boolean = false,
    /** As the contact card keeps it: "1997-12-18", or "--12-18" without the year. */
    val birthday: String? = null,
)

/** Everyone with a number, by name. Empty without contacts permission. */
class Contacts(
    private val context: Context,
) {
    fun all(): List<Contact> {
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return emptyList()
        val projection =
            arrayOf(
                Phone.CONTACT_ID,
                Phone.LOOKUP_KEY,
                Phone.DISPLAY_NAME_PRIMARY,
                Phone.NUMBER,
                Phone.PHOTO_THUMBNAIL_URI,
                Phone.PHOTO_URI,
                Phone.PHOTO_FILE_ID,
                Phone.STARRED,
            )
        val people = LinkedHashMap<Long, Contact>()
        context.contentResolver.query(Phone.CONTENT_URI, projection, null, null, "${Phone.SORT_KEY_PRIMARY}, ${Phone._ID}")?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val number = c.getString(3) ?: continue
                val known = people[id]
                people[id] =
                    when {
                        known == null -> {
                            Contact(
                                id = id,
                                lookupKey = c.getString(1).orEmpty(),
                                name = c.getString(2) ?: number,
                                numbers = listOf(number),
                                thumbnailUri = c.getString(4),
                                photoUri = if (c.isNull(6)) null else c.getString(5),
                                starred = c.getInt(7) == 1,
                            )
                        }

                        // The same number saved twice, with and without spaces, is one number.
                        known.numbers.none { numberKey(it) == numberKey(number) } -> {
                            known.copy(numbers = known.numbers + number)
                        }

                        else -> {
                            known
                        }
                    }
            }
        }
        if (people.isEmpty()) return emptyList()
        val birthdays = birthdays()
        if (birthdays.isEmpty()) return people.values.toList()
        return people.values.map { contact -> birthdays[contact.id]?.let { contact.copy(birthday = it) } ?: contact }
    }

    /** One small query for every birthday on a contact card, by contact. */
    private fun birthdays(): Map<Long, String> {
        val found = HashMap<Long, String>()
        context.contentResolver
            .query(
                Data.CONTENT_URI,
                arrayOf(Event.CONTACT_ID, Event.START_DATE),
                "${Data.MIMETYPE} = ? AND ${Event.TYPE} = ?",
                arrayOf(Event.CONTENT_ITEM_TYPE, Event.TYPE_BIRTHDAY.toString()),
                null,
            )?.use { c -> while (c.moveToNext()) c.getString(1)?.let { found.putIfAbsent(c.getLong(0), it) } }
        return found
    }
}

/** Two ways to write one number compare equal: the last ten digits, Bangla digits included, as in Bubble. */
fun numberKey(number: String): String =
    // Called for every call and contact, so it builds one string and nothing else.
    buildString(number.length) {
        for (c in number) {
            val digit = Character.digit(c, 10)
            if (digit >= 0) append('0' + digit)
        }
    }.takeLast(10)
