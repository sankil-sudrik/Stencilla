package com.stencilla.app.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.BuildConfig
import com.stencilla.app.R
import com.stencilla.app.ui.components.EmailCodeDialog
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.InkButton
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.theme.heading

private val STEPS = listOf(
    "Photograph what you wear" to "Clothes, shoes, watches, bags: colour, pattern and material are filled in for you.",
    "Ask for an outfit" to "From your own closet, to suit the weather.",
    "See it before you wear it" to "A picture of the full look, saved to your planner.",
)

@Composable
fun AuthScreen(
    onAuthSuccess: (isNewAccount: Boolean) -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var isLogin by rememberSaveable { mutableStateOf(true) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var fullName by rememberSaveable { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var forgotten by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.isAuthenticated) {
        if (uiState.isAuthenticated) onAuthSuccess(uiState.isNewAccount)
    }

    val filledIn = email.isNotBlank() && password.isNotBlank()
    val keyboard = LocalSoftwareKeyboardController.current
    val submit = {
        if (filledIn && !uiState.isLoading) {
            keyboard?.hide()  // it would cover an error
            if (isLogin) viewModel.login(email.trim(), password)
            else viewModel.register(email.trim(), password, fullName.trim().takeIf { it.isNotEmpty() })
        }
    }

    Box(Modifier.fillMaxSize().background(SColors.BgPage).clipToBounds()) {
        // The logo again, oversized and barely there, running off the page
        Image(
            painterResource(R.drawable.logo), null,
            colorFilter = ColorFilter.tint(SColors.G1),
            modifier = Modifier.align(Alignment.BottomStart).offset(x = (-60).dp, y = 40.dp)
                .wrapContentWidth(Alignment.Start, unbounded = true).requiredSize(740.dp, 400.dp).alpha(0.045f),
        )
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = SSpace.ScreenH).padding(top = 28.dp, bottom = 32.dp),
        ) {
            Column(Modifier.align(Alignment.CenterHorizontally), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painterResource(R.drawable.logo), "Stencilla",
                    colorFilter = ColorFilter.tint(SColors.G1), modifier = Modifier.width(250.dp).aspectRatio(344f / 186f),
                )
                Text(
                    "The Outfit Coach", style = heading(14).copy(letterSpacing = 0.3.em, fontWeight = FontWeight.SemiBold),
                    color = SColors.G1, modifier = Modifier.padding(top = 4.dp),
                )
            }

            Text(
                if (isLogin) "Welcome back" else "Start your closet", style = heading(36), color = SColors.G1,
                modifier = Modifier.padding(top = 32.dp).semantics { heading() },
            )
            Text(
                when {
                    BuildConfig.BETA -> "Beta for invited testers. Use the tester ID and password we sent you."
                    isLogin -> "Sign in to your closet and your plans."
                    else -> "Free, and it takes a minute."
                },
                style = BodyText, color = SColors.G3, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!isLogin) AuthField("Full name (optional)", fullName, { fullName = it })
                AuthField(if (BuildConfig.BETA) "Tester ID" else "Email", email, { email = it }, KeyboardType.Email)
                AuthField(
                    if (isLogin) "Password" else "Password, 8 characters or more", password, { password = it },
                    KeyboardType.Password, hidden = !passwordVisible, onDone = submit,
                ) {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            if (passwordVisible) "Hide password" else "Show password", tint = SColors.G3,
                        )
                    }
                }
                uiState.error?.takeIf { !forgotten }?.let {
                    Text(it, style = BodyText, color = SColors.Error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                InkButton(
                    when {
                        uiState.isLoading -> if (isLogin) "Signing in…" else "Creating your account…"
                        isLogin -> "Sign in"
                        else -> "Create account"
                    },
                    submit, Modifier.fillMaxWidth().padding(top = 6.dp).alpha(if (filledIn) 1f else 0.4f),
                    enabled = filledIn && !uiState.isLoading,
                )
                if (isLogin && !BuildConfig.BETA) TextButton(
                    onClick = { viewModel.clearError(); forgotten = true }, Modifier.align(Alignment.CenterHorizontally), enabled = !uiState.isLoading,
                ) { Text("Forgot password?", style = BodyText, color = SColors.G1) }
                if (!BuildConfig.BETA) InkButton(
                    if (isLogin) "New here? Create an account" else "I already have an account",
                    { isLogin = !isLogin; viewModel.clearError() }, Modifier.fillMaxWidth(), outlined = true, enabled = !uiState.isLoading,
                )
            }

            Column(Modifier.padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                STEPS.forEachIndexed { i, (title, text) ->
                    HorizontalDivider(color = SColors.G6)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("${i + 1}", style = heading(30), color = SColors.Brand, modifier = Modifier.width(22.dp))
                        Column {
                            Text(title, style = BodyText, fontWeight = FontWeight.SemiBold, color = SColors.G1)
                            Text(text, style = BodyText, fontSize = 13.sp, color = SColors.G3)
                        }
                    }
                }
            }
        }
    }

    if (forgotten) EmailCodeDialog(
        title = "New password", knownEmail = email.trim(), forPassword = true, uiState.isLoading, uiState.error,
        onSend = viewModel::sendResetCode, onConfirm = viewModel::resetPassword,
        onDismiss = { forgotten = false; viewModel.clearError() },
    )
}

@Composable
private fun AuthField(
    label: String, value: String, onChange: (String) -> Unit, type: KeyboardType = KeyboardType.Text,
    hidden: Boolean = false, onDone: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null,
) {
    TextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true, trailingIcon = trailing,
        visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = if (onDone != null) ImeAction.Done else ImeAction.Next),
        keyboardActions = KeyboardActions(onDone = onDone?.let { { it() } }),
        shape = SShapes.Card,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = SColors.Surface, unfocusedContainerColor = SColors.Surface,
            focusedIndicatorColor = SColors.G1, unfocusedIndicatorColor = SColors.G6,
            focusedLabelColor = SColors.G1, unfocusedLabelColor = SColors.G3, cursorColor = SColors.Brand,
        ),
        modifier = Modifier.fillMaxWidth().border(1.dp, SColors.G6, SShapes.Card),
    )
}
