package io.github.saif64.bubblephone.card

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.provider.ContactsContract
import android.telecom.TelecomManager
import androidx.core.content.FileProvider
import androidx.core.content.edit
import io.github.saif64.bubblephone.phone.Sim
import java.io.File

/** What goes on your card: the name, a number for each SIM, and which SIMs' numbers are in the code. */
data class MyCard(
    val name: String,
    /** Keyed by the SIM's phone account id. */
    val numbers: Map<String, String>,
    /** The SIMs whose numbers are in the code; empty means all of them. */
    val picked: Set<String>,
)

/** Your card, kept on this phone. The name and numbers come from the phone when it knows them, and you can change both. */
class MyCardStore(
    private val context: Context,
    private val prefs: SharedPreferences = context.getSharedPreferences("card", Context.MODE_PRIVATE),
) {
    /** Runs off the main thread: it reads the contacts store and telephony. */
    fun read(sims: List<Sim>): MyCard {
        val name = prefs.getString(NAME, null) ?: ownName().orEmpty()
        val numbers =
            sims.associate { sim ->
                val id = sim.handle.id
                id to (prefs.getString(NUMBER + id, null) ?: lineNumber(sim).orEmpty())
            }
        val picked = prefs.getStringSet(PICKED, null)?.toSet().orEmpty()
        return MyCard(name, numbers, picked)
    }

    fun save(card: MyCard) =
        prefs.edit {
            putString(NAME, card.name)
            card.numbers.forEach { (id, number) -> putString(NUMBER + id, number) }
            putStringSet(PICKED, card.picked)
        }

    /** The name on the phone's own contact card ("Me"), if it has one. */
    private fun ownName(): String? {
        if (!granted(Manifest.permission.READ_CONTACTS)) return null
        return runCatching {
            context.contentResolver
                .query(ContactsContract.Profile.CONTENT_URI, arrayOf(ContactsContract.Profile.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** The SIM's own number, when the SIM carries it and you let bubblePhone read phone numbers. */
    @SuppressLint("MissingPermission") // Checked just above.
    private fun lineNumber(sim: Sim): String? {
        if (!granted(Manifest.permission.READ_PHONE_NUMBERS)) return null
        return runCatching { context.getSystemService(TelecomManager::class.java).getLine1Number(sim.handle) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    private fun granted(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val NAME = "name"
        const val NUMBER = "number:"
        const val PICKED = "picked"
    }
}

/** The card's numbers in the code: the picked SIMs', or every SIM's when none is picked. Blank ones are left out. */
fun MyCard.inCode(sims: List<Sim>): Card {
    val ids = sims.map { it.handle.id }.filter { picked.isEmpty() || it in picked }
    return Card(name.trim(), ids.mapNotNull { numbers[it]?.trim()?.takeIf(String::isNotEmpty) })
}

/** A share sheet for [card]'s code as a picture, written to the app's cache. Runs off the main thread. */
fun shareCardIntent(
    context: Context,
    card: Card,
    title: String,
): Intent {
    val folder = File(context.cacheDir, "cards").apply { mkdirs() }
    val file = File(folder, "contact-card.png")
    file.outputStream().use { qrPicture(vCard(card)).compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.cards", file)
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return Intent.createChooser(send, title)
}

private const val PNG_QUALITY = 100
