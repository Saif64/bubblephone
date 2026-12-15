package io.github.saif64.bubblephone.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import io.github.saif64.bubblephone.design.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class StrangerMode { Ring, Expected, Quiet }

/** Who counts as expected when strangers are otherwise quiet. */
enum class Expect { Texts, CalledThisWeek, SavedForWeek, TriesTwice }

data class Settings(
    val softStart: Boolean = true,
    val flipToHush: Boolean = true,
    val twiceRingsLoud: Boolean = true,
    val sayName: Boolean = false,
    val strangers: StrangerMode = StrangerMode.Expected,
    val expect: Set<Expect> = Expect.entries.toSet(),
    /** Null until edited: then the app's own four. */
    val replies: List<String>? = null,
    val photos: Boolean = true,
    val hideNames: Boolean = false,
    val theme: ThemeMode = ThemeMode.Auto,
)

class SettingsStore(
    private val prefs: SharedPreferences,
) {
    private val current = MutableStateFlow(read())
    val settings: StateFlow<Settings> = current

    fun change(edit: Settings.() -> Settings) {
        val new = current.value.edit()
        prefs.edit {
            putBoolean("soft_start", new.softStart)
            putBoolean("flip_to_hush", new.flipToHush)
            putBoolean("twice_rings_loud", new.twiceRingsLoud)
            putBoolean("say_name", new.sayName)
            putString("strangers", new.strangers.name)
            putStringSet("expect", new.expect.mapTo(HashSet()) { it.name })
            putString("replies", new.replies?.joinToString("\n"))
            putBoolean("photos", new.photos)
            putBoolean("hide_names", new.hideNames)
            putString("theme", new.theme.name)
        }
        current.value = new
    }

    private fun read(): Settings {
        val base = Settings()
        return Settings(
            softStart = prefs.getBoolean("soft_start", base.softStart),
            flipToHush = prefs.getBoolean("flip_to_hush", base.flipToHush),
            twiceRingsLoud = prefs.getBoolean("twice_rings_loud", base.twiceRingsLoud),
            sayName = prefs.getBoolean("say_name", base.sayName),
            strangers = StrangerMode.entries.find { it.name == prefs.getString("strangers", null) } ?: base.strangers,
            expect =
                prefs.getStringSet("expect", null)?.let { names -> Expect.entries.filterTo(HashSet()) { it.name in names } } ?: base.expect,
            replies = prefs.getString("replies", null)?.split("\n")?.filter { it.isNotBlank() },
            photos = prefs.getBoolean("photos", base.photos),
            hideNames = prefs.getBoolean("hide_names", base.hideNames),
            theme = ThemeMode.entries.find { it.name == prefs.getString("theme", null) } ?: base.theme,
        )
    }
}
