package io.github.saif64.bubblephone.edit

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.data.ContactDraft
import io.github.saif64.bubblephone.data.ContactWriter
import io.github.saif64.bubblephone.data.Labelled
import io.github.saif64.bubblephone.data.PhotoChange
import io.github.saif64.bubblephone.data.numberKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The editor's state. [shownPhoto] is the picked picture before it is saved, else the contact's own. */
data class EditState(
    val loaded: Boolean = false,
    val before: ContactDraft? = null,
    val draft: ContactDraft = ContactDraft(),
    val photo: PhotoChange = PhotoChange.None,
    val shownPhoto: String? = null,
    /** The shown photo is large enough to fill the call screen, so the editor needn't suggest a taller one. */
    val fillsScreen: Boolean = true,
    val saving: Boolean = false,
    val message: Int? = null,
    /** Set once saved: the contact's lookup URI. */
    val saved: Uri? = null,
)

/** Loads and saves off the main thread, and keeps the form through a rotation. */
class ContactEditModel(
    private val writer: ContactWriter,
    private val ask: EditAsk,
) : ViewModel() {
    private val mutable = MutableStateFlow(EditState())
    val state: StateFlow<EditState> = mutable

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val before = ask.contactId?.let(writer::load)
            val base = before ?: ContactDraft(account = writer.defaultAccount())
            val draft = filled(base, ask)
            val fills = draft.photoUri == null || draft.contactId?.let(writer::posterFills) == true
            mutable.value = EditState(loaded = true, before = before, draft = draft, shownPhoto = draft.photoUri, fillsScreen = fills)
        }
    }

    fun change(draft: ContactDraft) = mutable.update { it.copy(draft = draft, message = null) }

    fun pickPhoto(uri: Uri) {
        mutable.update { it.copy(shownPhoto = uri.toString(), message = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val jpeg = writer.photoFrom(uri)
            val poster = jpeg?.let { writer.posterFrom(uri) }
            mutable.update {
                if (jpeg == null) {
                    it.copy(shownPhoto = it.draft.photoUri, photo = PhotoChange.None, message = R.string.edit_photo_unreadable)
                } else {
                    it.copy(photo = PhotoChange.Set(jpeg, poster), fillsScreen = poster?.let(writer::posterFills) == true)
                }
            }
        }
    }

    fun removePhoto() =
        mutable.update {
            it.copy(
                shownPhoto = null,
                fillsScreen = true,
                photo =
                    if (it.draft.photoUri !=
                        null
                    ) {
                        PhotoChange.Remove
                    } else {
                        PhotoChange.None
                    },
            )
        }

    fun save() {
        val now = mutable.value
        if (!now.loaded || now.saving) return
        val draft = now.draft
        if (draft.name.isBlank() && draft.numbers.all { it.value.isBlank() } && draft.emails.all { it.value.isBlank() }) {
            mutable.update { it.copy(message = R.string.edit_empty) }
            return
        }
        mutable.update { it.copy(saving = true, message = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val uri = writer.save(now.before, draft, now.photo)
            mutable.update {
                if (uri ==
                    null
                ) {
                    it.copy(saving = false, message = R.string.edit_failed)
                } else {
                    it.copy(saving = false, saved = uri)
                }
            }
        }
    }

    fun refused() = mutable.update { it.copy(message = R.string.edit_needs_permission) }
}

/** What another app or screen asked to fill in, added to what the contact already has. */
internal fun filled(
    base: ContactDraft,
    ask: EditAsk,
): ContactDraft {
    val numbers =
        base.numbers +
            ask.numbers
                .filter { number -> base.numbers.none { numberKey(it.value) == numberKey(number) } }
                .distinctBy(::numberKey)
                .map { Labelled(it, Phone.TYPE_MOBILE) }
    val emails =
        base.emails +
            ask.emails
                .filter { address -> base.emails.none { it.value.equals(address, ignoreCase = true) } }
                .map { Labelled(it, Email.TYPE_HOME) }
    return base.copy(
        name = base.name.ifBlank { ask.name.orEmpty() },
        // Someone new starts with an empty number to type in.
        numbers = if (base.contactId == null && numbers.isEmpty()) listOf(Labelled("", Phone.TYPE_MOBILE)) else numbers,
        emails = emails,
    )
}

/**
 * The editor with everything it needs: the form, the photo picker, the contacts permission.
 * [onDone] gets the saved contact, or null when the person went back.
 */
@Composable
fun ContactEditRoute(
    ask: EditAsk,
    top: Dp,
    bottom: Dp,
    onDone: (Uri?) -> Unit,
) {
    val context = LocalContext.current
    val model = viewModel { ContactEditModel(ContactWriter(context.applicationContext), ask) }
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { state.saved?.let(onDone) }
    // Android's photo picker: no storage permission, and only the picked picture is shared.
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(model::pickPhoto) }
    val allow =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) model.save() else model.refused()
        }
    ContactEditScreen(
        draft = state.draft,
        photo = state.shownPhoto,
        fillsScreen = state.fillsScreen,
        saving = state.saving || !state.loaded,
        message = state.message?.let { stringResource(it) },
        top = top,
        bottom = bottom,
        onChange = model::change,
        onPickPhoto = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onRemovePhoto = model::removePhoto,
        onBack = { onDone(null) },
        onSave = { if (context.canWriteContacts()) model.save() else allow.launch(Manifest.permission.WRITE_CONTACTS) },
    )
}

private fun Context.canWriteContacts() = checkSelfPermission(Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED
