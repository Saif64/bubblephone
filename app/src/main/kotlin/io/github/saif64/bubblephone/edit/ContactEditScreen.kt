package io.github.saif64.bubblephone.edit

import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saif64.bubblephone.R
import io.github.saif64.bubblephone.data.ContactDraft
import io.github.saif64.bubblephone.data.Labelled
import io.github.saif64.bubblephone.design.Avatar
import io.github.saif64.bubblephone.design.BackButton
import io.github.saif64.bubblephone.design.BubbleColors
import io.github.saif64.bubblephone.design.BubbleIcons
import io.github.saif64.bubblephone.design.BubbleType
import io.github.saif64.bubblephone.design.GroupTitle
import io.github.saif64.bubblephone.design.Headline
import io.github.saif64.bubblephone.design.PillButton
import io.github.saif64.bubblephone.design.RoundButton

/** The kinds a number can be, in the order a tap goes through them. */
private val PhoneKinds = listOf(Phone.TYPE_MOBILE, Phone.TYPE_HOME, Phone.TYPE_WORK, Phone.TYPE_OTHER)
private val EmailKinds = listOf(Email.TYPE_HOME, Email.TYPE_WORK, Email.TYPE_OTHER)

/**
 * Create or change a contact, in bubblePhone's own look (ADR-007). Stateless: every change goes
 * to [onChange] as a whole draft.
 */
@Composable
fun ContactEditScreen(
    draft: ContactDraft,
    photo: String?,
    saving: Boolean,
    message: String?,
    top: Dp,
    bottom: Dp,
    onChange: (ContactDraft) -> Unit,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
    /** False when the photo is too small to fill the call screen: a short line then suggests a taller one. */
    fillsScreen: Boolean = true,
) {
    val isNew = draft.contactId == null
    Column(
        Modifier
            .fillMaxSize()
            .background(BubbleColors.Background)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = top, bottom = bottom),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            BackButton(stringResource(R.string.cancel), onBack)
            PillButton(
                stringResource(if (saving) R.string.edit_saving else R.string.save),
                { if (!saving) onSave() },
                BubbleColors.Accent,
                BubbleColors.OnAccent,
                height = 44.dp,
            )
        }
        Headline(
            AnnotatedString(stringResource(if (isNew) R.string.edit_new else R.string.edit_title)),
            44f,
            Modifier.padding(top = 14.dp).semantics { heading() },
            line = 0.98f,
        )

        Column(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val change = stringResource(if (photo == null) R.string.edit_add_photo else R.string.edit_change_photo)
            Box(
                Modifier
                    .clickable(role = Role.Button, onClickLabel = change, onClick = onPickPhoto)
                    .semantics { contentDescription = change },
            ) {
                Avatar(draft.name.ifBlank { "+" }, photo, PHOTO)
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .background(BubbleColors.Surface, CircleShape)
                        .border(1.dp, BubbleColors.Border, CircleShape)
                        .padding(8.dp),
                ) {
                    Icon(painterResource(BubbleIcons.Camera), contentDescription = null, Modifier.size(18.dp), BubbleColors.TextPrimary)
                }
            }
            Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                PillButton(
                    change,
                    onPickPhoto,
                    BubbleColors.Surface,
                    BubbleColors.TextPrimary,
                    height = 40.dp,
                    border = BubbleColors.Border,
                )
                if (photo != null) {
                    PillButton(
                        stringResource(R.string.edit_remove_photo),
                        onRemovePhoto,
                        Color.Transparent,
                        BubbleColors.MissedText,
                        height = 40.dp,
                    )
                }
            }
            if (photo != null && !fillsScreen) {
                Text(
                    stringResource(R.string.edit_photo_fill_hint),
                    Modifier.padding(top = 8.dp),
                    color = BubbleColors.TextSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        GroupTitle(stringResource(R.string.edit_name))
        Field(
            draft.name,
            { onChange(draft.copy(name = it)) },
            stringResource(R.string.edit_name),
            KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )

        GroupTitle(stringResource(R.string.edit_numbers))
        Rows(
            draft.numbers,
            PhoneKinds,
            stringResource(R.string.edit_number),
            KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
            kindName = { type, label -> Phone.getTypeLabel(LocalContext.current.resources, type, label).toString() },
            onRows = { onChange(draft.copy(numbers = it)) },
        )
        AddLink(
            stringResource(R.string.edit_add_number),
        ) { onChange(draft.copy(numbers = draft.numbers + Labelled("", Phone.TYPE_MOBILE))) }

        GroupTitle(stringResource(R.string.edit_emails))
        Rows(
            draft.emails,
            EmailKinds,
            stringResource(R.string.edit_email),
            KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            kindName = { type, label -> Email.getTypeLabel(LocalContext.current.resources, type, label).toString() },
            onRows = { onChange(draft.copy(emails = it)) },
        )
        AddLink(stringResource(R.string.edit_add_email)) { onChange(draft.copy(emails = draft.emails + Labelled("", Email.TYPE_HOME))) }

        Text(
            if (draft.account.type == null) {
                stringResource(R.string.edit_on_phone)
            } else {
                stringResource(R.string.edit_in_account, draft.account.name ?: draft.account.type)
            },
            Modifier.padding(start = 2.dp, end = 2.dp, top = 20.dp),
            color = BubbleColors.TextSecondary,
            fontSize = 13.sp,
        )
        if (message != null) {
            Text(
                message,
                Modifier.padding(start = 2.dp, end = 2.dp, top = 10.dp),
                color = BubbleColors.MissedText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** Numbers or addresses, each with its kind and a way to take it off. */
@Composable
private fun Rows(
    rows: List<Labelled>,
    kinds: List<Int>,
    hint: String,
    keyboard: KeyboardOptions,
    kindName: @Composable (Int, String?) -> String,
    onRows: (List<Labelled>) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEachIndexed { index, row ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(
                    row.value,
                    { onRows(rows.toMutableList().also { list -> list[index] = row.copy(value = it) }) },
                    hint,
                    keyboard,
                    Modifier.weight(1f),
                )
                val kind = kindName(row.type, row.label)
                val next = stringResource(R.string.edit_kind, kind)
                PillButton(
                    kind,
                    {
                        // A custom kind from another app becomes the first of ours, then goes round.
                        val at = kinds.indexOf(row.type)
                        val type = kinds[(at + 1) % kinds.size]
                        onRows(rows.toMutableList().also { list -> list[index] = row.copy(type = type, label = null) })
                    },
                    BubbleColors.Surface,
                    BubbleColors.TextPrimary,
                    // One width for every kind, so the fields above and below line up.
                    Modifier.widthIn(min = 72.dp).semantics { contentDescription = next },
                    height = 44.dp,
                    size = 13.sp,
                    border = BubbleColors.Border,
                    side = 12.dp,
                )
                RoundButton(
                    BubbleIcons.Close,
                    stringResource(R.string.edit_remove, row.value.ifBlank { kind }),
                    { onRows(rows.filterIndexed { i, _ -> i != index }) },
                    Color.Transparent,
                    BubbleColors.TextSecondary,
                    size = 44.dp,
                    iconSize = 18.dp,
                )
            }
        }
    }
}

@Composable
private fun Field(
    value: String,
    onValue: (String) -> Unit,
    hint: String,
    keyboard: KeyboardOptions,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(BubbleColors.Surface, shape)
            .border(1.dp, BubbleColors.Border, shape)
            .padding(horizontal = 14.dp)
            .wrapContentHeight(Alignment.CenterVertically),
    ) {
        if (value.isEmpty()) Text(hint, color = BubbleColors.TextSecondary, fontSize = 16.sp)
        BasicTextField(
            value,
            onValue,
            Modifier.fillMaxWidth().semantics { contentDescription = hint },
            textStyle = BubbleType.Default.copy(color = BubbleColors.TextPrimary, fontSize = 16.sp),
            cursorBrush = SolidColor(BubbleColors.Link),
            singleLine = true,
            keyboardOptions = keyboard,
        )
    }
}

@Composable
private fun AddLink(
    text: String,
    onClick: () -> Unit,
) = Text(
    text,
    Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 44.dp)
        .padding(horizontal = 2.dp)
        .wrapContentHeight(Alignment.CenterVertically),
    color = BubbleColors.Link,
    fontSize = 14.sp,
    fontWeight = FontWeight.SemiBold,
)

private val PHOTO = 112.dp
