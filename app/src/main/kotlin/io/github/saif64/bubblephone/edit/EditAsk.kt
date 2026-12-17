package io.github.saif64.bubblephone.edit

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import android.provider.ContactsContract.Intents.Insert
import io.github.saif64.bubblephone.data.ContactWriter

/** What the editor opens: a saved contact by [contactId], or someone new with these filled in. Both add the values. */
data class EditAsk(
    val contactId: Long? = null,
    val name: String? = null,
    val numbers: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
) {
    /** Opens the editor. It is a screen of its own, so its memory goes when it closes. */
    fun intent(context: Context): Intent =
        Intent(context, ContactEditActivity::class.java)
            .setAction(if (contactId != null) Intent.ACTION_EDIT else Intent.ACTION_INSERT)
            .apply {
                if (contactId != null) data = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
                putExtra(Insert.NAME, name)
                numbers.getOrNull(0)?.let { putExtra(Insert.PHONE, it) }
                numbers.getOrNull(1)?.let { putExtra(Insert.SECONDARY_PHONE, it) }
                numbers.getOrNull(2)?.let { putExtra(Insert.TERTIARY_PHONE, it) }
                emails.getOrNull(0)?.let { putExtra(Insert.EMAIL, it) }
                emails.getOrNull(1)?.let { putExtra(Insert.SECONDARY_EMAIL, it) }
                emails.getOrNull(2)?.let { putExtra(Insert.TERTIARY_EMAIL, it) }
            }

    companion object {
        /**
         * Another app's add or edit contact. Null for anything else. Only the values the
         * stock editor takes are read; nothing is written until the person presses Save.
         */
        fun fromIntent(
            intent: Intent,
            writer: ContactWriter,
        ): EditAsk? {
            val action = intent.action ?: return null
            if (action !in ACTIONS) return null
            val extras = intent.extras

            fun text(key: String) =
                extras
                    ?.getCharSequence(key)
                    ?.toString()
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            val numbers = listOfNotNull(text(Insert.PHONE), text(Insert.SECONDARY_PHONE), text(Insert.TERTIARY_PHONE))
            val emails = listOfNotNull(text(Insert.EMAIL), text(Insert.SECONDARY_EMAIL), text(Insert.TERTIARY_EMAIL))
            val name = text(Insert.NAME)
            val id =
                when (action) {
                    Intent.ACTION_EDIT -> intent.data?.let(writer::contactIdOf)

                    // "Add to contacts" for a number already saved opens that contact.
                    Intent.ACTION_INSERT_OR_EDIT -> numbers.firstNotNullOfOrNull(writer::contactWithNumber)

                    else -> null
                }
            return EditAsk(id, name, numbers, emails)
        }

        private val ACTIONS = setOf(Intent.ACTION_EDIT, Intent.ACTION_INSERT, Intent.ACTION_INSERT_OR_EDIT)
    }
}
