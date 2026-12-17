package io.github.saif64.bubblephone.edit

import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import io.github.saif64.bubblephone.data.ContactAccount
import io.github.saif64.bubblephone.data.ContactDraft
import io.github.saif64.bubblephone.data.Labelled
import io.github.saif64.bubblephone.design.ThemeMode
import io.github.saif64.bubblephone.testing.MOCKUP
import io.github.saif64.bubblephone.testing.snap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = MOCKUP)
class ContactEditScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun edit_contact() =
        show(
            ContactDraft(
                contactId = 1,
                rawContactId = 1,
                name = "Rafi Ahmed",
                numbers =
                    listOf(
                        Labelled("01711 000001", Phone.TYPE_MOBILE, dataId = 1),
                        Labelled("02 9881234", Phone.TYPE_WORK, dataId = 2),
                    ),
                emails = listOf(Labelled("rafi@example.com", Email.TYPE_HOME, dataId = 3)),
                account = ContactAccount("com.google", "you@example.com"),
            ),
        )

    @Test
    fun new_contact() = show(ContactDraft(numbers = listOf(Labelled("01000482019", Phone.TYPE_MOBILE))))

    @Test
    fun new_contact_night() =
        show(ContactDraft(numbers = listOf(Labelled("", Phone.TYPE_MOBILE))), ThemeMode.Night, "Add a name or a number first.")

    private fun show(
        draft: ContactDraft,
        mode: ThemeMode = ThemeMode.Day,
        message: String? = null,
    ) = compose.snap(1f, mode) {
        ContactEditScreen(draft, null, false, message, 44.dp, 24.dp, {}, {}, {}, {}, {})
    }
}
