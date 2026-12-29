package com.stencilla.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.stencilla.app.ui.designsystem.SColors

private const val CODE_LENGTH = 6
private const val MIN_PASSWORD = 8   // same limits as the backend

/** Sends a code to an address and takes it back: to set a new password ([forPassword]) or to confirm the account's own address. */
@Composable
fun EmailCodeDialog(
    title: String, knownEmail: String, forPassword: Boolean, isBusy: Boolean, error: String?,
    onSend: (email: String, onSent: () -> Unit) -> Unit,
    onConfirm: (email: String, code: String, newPassword: String) -> Unit,
    onDismiss: () -> Unit,
) {
    // Saved, because reading the mail means leaving the app
    var isSent by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf(knownEmail) }
    var code by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val send = { onSend(email.trim()) { isSent = true; code = "" } }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(dismissOnClickOutside = false),   // a tap beside it must not lose the code
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when {
                        !isSent && forPassword -> "Enter the email you signed up with. We send a 6-digit code to it."
                        !isSent -> "We send a 6-digit code to $email. A confirmed email lets you back in if you forget your password."
                        forPassword -> "If there is an account for ${email.trim()}, a code is on its way. It works for 15 minutes. Look in the spam folder too."
                        else -> "A code is on its way to $email. It works for 15 minutes. Look in the spam folder too."
                    },
                )
                if (!isSent && forPassword) Field("Email", email, KeyboardType.Email) { email = it }
                if (isSent) {
                    Field("6-digit code", code, KeyboardType.NumberPassword) { typed -> code = typed.filter { it in '0'..'9' }.take(CODE_LENGTH) }
                    if (forPassword) Field("New password, $MIN_PASSWORD+ characters", password, KeyboardType.Password) { password = it }
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                if (isSent) TextButton(onClick = send, enabled = !isBusy, contentPadding = PaddingValues(0.dp)) {
                    Text("Send a new code", color = SColors.BrandDark)
                }
            }
        },
        confirmButton = {
            val isReady = if (isSent) code.length == CODE_LENGTH && (!forPassword || password.length >= MIN_PASSWORD) else email.isNotBlank()
            TextButton(onClick = { if (isSent) onConfirm(email.trim(), code, password) else send() }, enabled = isReady && !isBusy) {
                Text(
                    when {
                        isBusy -> "Please wait…"
                        !isSent -> "Send code"
                        forPassword -> "Save and sign in"
                        else -> "Confirm"
                    },
                    color = if (isReady && !isBusy) SColors.BrandDark else SColors.G4,
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel", color = SColors.BrandDark) } },
    )
}

@Composable
private fun Field(label: String, value: String, type: KeyboardType, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        visualTransformation = if (type == KeyboardType.Password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = type), modifier = Modifier.fillMaxWidth(),
    )
}
