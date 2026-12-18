package com.bilhaqtech.win11launcher

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The name of the person using the launcher, shown in the Start menu and on the lock screen. */
object UserProfile {
    /** Windows allows 20 characters in a local account name. */
    const val MAX_LENGTH = 20

    private const val PREFS = "user_profile"
    private const val KEY_NAME = "name"
    private val _name = MutableStateFlow<String?>(null)
    private var loaded = false

    /** Null until the user chose a name. */
    fun name(context: Context): StateFlow<String?> {
        if (!loaded) {
            loaded = true
            _name.value = prefs(context).getString(KEY_NAME, null)
        }
        return _name
    }

    fun setName(context: Context, name: String) {
        val clean = clean(name) ?: return
        prefs(context).edit { putString(KEY_NAME, clean) }
        loaded = true
        _name.value = clean
    }

    /** Trimmed, single spaces, at most [MAX_LENGTH] characters; null if nothing is left. */
    fun clean(name: String): String? =
        name.trim().replace(Regex("\\s+"), " ").take(MAX_LENGTH).trim().ifEmpty { null }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

class UserStrings(val title: String, val body: String, val placeholder: String, val next: String, val cancel: String, val change: String)

private val EnglishUser = UserStrings(
    title = "Who's going to use this device?",
    body = "Enter your name. It shows in the Start menu and on the lock screen.",
    placeholder = "Name",
    next = "Next",
    cancel = "Cancel",
    change = "Change account name",
)

private val IndonesianUser = UserStrings(
    title = "Siapa yang akan menggunakan perangkat ini?",
    body = "Masukkan nama Anda. Nama ini tampil di menu Start dan di layar kunci.",
    placeholder = "Nama",
    next = "Berikutnya",
    cancel = "Batal",
    change = "Ubah nama akun",
)

@Composable
fun userStrings() = if (LocalStrings.current === IndonesianStrings) IndonesianUser else EnglishUser

/**
 * Asks for the user's name, like the Windows setup does. On first start it cannot be dismissed
 * ([onCancel] null); from the Start menu it renames the account.
 */
@Composable
fun UserNameDialog(
    initial: String,
    onDone: (String) -> Unit,
    onCancel: (() -> Unit)?,
    /** Set to reuse the dialog for another name, such as the device's. */
    title: String? = null,
    body: String? = null,
) {
    val s = userStrings()
    var value by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val valid = UserProfile.clean(value) != null
    val submit = { UserProfile.clean(value)?.let(onDone) }
    DialogFrame {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(Color(0xFF3A6EA5)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
        Text(title ?: if (onCancel == null) s.title else s.change, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(body ?: s.body, color = Color(0xFFB8C2CC).tone, fontSize = 12.sp)
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Color(0xFF131824).tone)
                .border(1.dp, Appearance.accent, RoundedCornerShape(4.dp)).padding(8.dp)
        ) {
            if (value.isEmpty()) Text(s.placeholder, color = Color(0xFF6B7785).tone, fontSize = 13.sp)
            BasicTextField(
                value = value,
                onValueChange = { value = it.take(UserProfile.MAX_LENGTH) },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                cursorBrush = SolidColor(Appearance.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("user_name_field")
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            if (onCancel != null) DialogButton(s.cancel, primary = false, tag = "user_name_cancel", onClick = onCancel)
            DialogButton(s.next, primary = valid, tag = "user_name_next") { submit() }
        }
    }
}
