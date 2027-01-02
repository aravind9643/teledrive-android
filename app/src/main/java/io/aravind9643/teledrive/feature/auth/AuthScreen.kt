package io.aravind9643.teledrive.feature.auth

import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.remote.telegram.AuthState
import io.aravind9643.teledrive.data.remote.telegram.AuthStep
import io.aravind9643.teledrive.ui.components.FolderBadge
import io.aravind9643.teledrive.ui.components.KindBadge
import io.aravind9643.teledrive.ui.components.ShapeIcon
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

class AuthActions(
    val saveKeys: (Int, String) -> Unit = { _, _ -> },
    val phone: (String) -> Unit = {},
    val code: (String) -> Unit = {},
    val password: (String) -> Unit = {},
    val qr: () -> Unit = {},
    val startOver: () -> Unit = {},
    val proxy: () -> Unit = {},
    val resend: () -> Unit = {},
)

@Composable
fun AuthScreen(state: AuthState, actions: AuthActions) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ShapeCluster(Modifier.padding(top = 24.dp, bottom = 32.dp))
            Column(Modifier.widthIn(max = 440.dp).fillMaxWidth()) {
                // Keyed by kind of step, so an error doesn't replay the entrance.
                AnimatedContent(state.step, contentKey = { it::class }, label = "step") { step ->
                    when (step) {
                        AuthStep.Starting -> Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) { LoadingIndicator(Modifier.size(72.dp)) }
                        AuthStep.NeedsApiKeys -> KeysStep(state, actions)
                        AuthStep.Phone -> PhoneStep(state, actions)
                        is AuthStep.Code -> CodeStep(step, state, actions)
                        is AuthStep.Password -> PasswordStep(step, state, actions)
                        is AuthStep.Qr -> QrStep(step, actions)
                        is AuthStep.Elsewhere -> Column {
                            Heading(step.title, step.reason)
                            StartOver(actions)
                        }
                        is AuthStep.Unsupported -> Heading("TeleDrive can't start", step.reason)
                        is AuthStep.SignedIn -> Unit
                    }
                }
                TextButton(actions.proxy, Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Telegram blocked here? Use a proxy") }
            }
        }
    }
}

/** The kinds of things a drive holds, gathered around the "safe" mark. */
@Composable
private fun ShapeCluster(modifier: Modifier = Modifier) {
    Box(modifier.size(280.dp, 188.dp), Alignment.Center) {
        KindBadge(FileKind.IMAGE, Modifier.offset((-92).dp, (-36).dp), 84.dp)
        KindBadge(FileKind.VIDEO, Modifier.offset(94.dp, (-44).dp), 68.dp)
        KindBadge(FileKind.DOCUMENT, Modifier.offset(92.dp, 44.dp), 80.dp)
        KindBadge(FileKind.AUDIO, Modifier.offset((-76).dp, 54.dp), 64.dp)
        FolderBadge(Modifier.offset(0.dp, (-4).dp), 120.dp)
        ShapeIcon(
            Icons.Rounded.CloudDone, MaterialShapes.Circle,
            MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary, Modifier.offset(38.dp, 48.dp), 48.dp,
        )
    }
}

@Composable
private fun Heading(title: String, body: String) {
    Column(Modifier.padding(bottom = 24.dp), Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMediumEmphasized)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Submit(label: String, state: AuthState, enabled: Boolean, onClick: () -> Unit) {
    val height = ButtonDefaults.MediumContainerHeight
    Button(onClick, ButtonDefaults.shapesFor(height), Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(height), enabled = enabled && !state.busy) {
        if (state.busy) LoadingIndicator(Modifier.size(32.dp)) else Text(label, style = ButtonDefaults.textStyleFor(height))
    }
}

@Composable
private fun Field(
    value: String, onChange: (String) -> Unit, label: String, state: AuthState,
    keyboard: KeyboardType, hint: String? = null, secret: Boolean = false, last: Boolean = true, onDone: () -> Unit = {},
) {
    var shown by remember { mutableStateOf(false) }
    val note = state.error.takeIf { last } ?: hint
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth().padding(bottom = 4.dp),
        label = { Text(label) }, singleLine = true, isError = last && state.error != null,
        supportingText = note?.let { { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } },
        visualTransformation = if (secret && !shown) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (secret) { { IconButton({ shown = !shown }) { Icon(if (shown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (shown) "Hide" else "Show") } } } else null,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = if (last) ImeAction.Done else ImeAction.Next, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        shape = MaterialTheme.shapes.large,
    )
}

@Composable
private fun KeysStep(state: AuthState, actions: AuthActions) {
    var id by rememberSaveable { mutableStateOf("") }
    var hash by rememberSaveable { mutableStateOf("") }
    val browser = LocalUriHandler.current
    val submit = { actions.saveKeys(id.toIntOrNull() ?: 0, hash) }
    Column {
        Heading("Bring your own keys", "TeleDrive talks to Telegram directly, with keys that belong to you. Create an app on my.telegram.org and copy its two values here. They stay on this phone.")
        Field(id, { id = it.filter(Char::isDigit).take(10) }, "API ID", state, KeyboardType.Number, last = false)
        Field(hash, { hash = it.trim() }, "API hash", state, KeyboardType.Password, onDone = submit)
        Submit("Continue", state, id.isNotEmpty() && hash.isNotEmpty(), submit)
        TextButton({ browser.openUri("https://my.telegram.org/apps") }, Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Open my.telegram.org") }
    }
}

@Composable
private fun PhoneStep(state: AuthState, actions: AuthActions) {
    var number by rememberSaveable { mutableStateOf("+") }
    val submit = { actions.phone(number) }
    Column {
        Heading("Your files, in your Telegram", "Sign in with the number of your Telegram account. Files go to a private channel only you can see.")
        Field(number, { number = "+" + it.filter { c -> c.isDigit() || c == ' ' }.trimStart() }, "Phone number", state, KeyboardType.Phone, "Start with the country code", onDone = submit)
        Submit("Send code", state, number.count(Char::isDigit) >= 7, submit)
        TextButton(actions.qr, Modifier.fillMaxWidth().padding(top = 8.dp), enabled = !state.busy) { Text("Use a QR code instead") }
    }
}

@Composable
private fun CodeStep(step: AuthStep.Code, state: AuthState, actions: AuthActions) {
    var code by rememberSaveable { mutableStateOf("") }
    Column {
        Heading("Enter the code", "For ${step.phone.ifBlank { "your number" }}. ${step.sent}")
        Field(code, { code = it.filter(Char::isDigit).take(8) }, "Code", state, KeyboardType.NumberPassword) { actions.code(code) }
        Submit("Sign in", state, code.length >= 5) { actions.code(code) }
        if (step.resendAt > 0) {
            val left by androidx.compose.runtime.produceState(1L, step.resendAt) {
                while (true) { value = (step.resendAt - System.currentTimeMillis() + 999) / 1000; if (value <= 0) break; kotlinx.coroutines.delay(500) }
            }
            TextButton(actions.resend, Modifier.fillMaxWidth().padding(top = 8.dp), enabled = left <= 0 && !state.busy) { Text(if (left > 0) "Send it another way in $left s" else "Send it another way") }
        }
        StartOver(actions)
    }
}

@Composable
private fun PasswordStep(step: AuthStep.Password, state: AuthState, actions: AuthActions) {
    var password by remember { mutableStateOf("") } // Never written to saved state.
    Column {
        Heading("Two-step password", "Your account has an extra password. It's checked by Telegram and not kept by TeleDrive.")
        Field(password, { password = it }, "Password", state, KeyboardType.Password, step.hint.takeIf { it.isNotBlank() }?.let { "Your hint: $it" }, secret = true) { actions.password(password) }
        Submit("Unlock", state, password.isNotEmpty()) { actions.password(password) }
        StartOver(actions)
    }
}

@Composable
private fun QrStep(step: AuthStep.Qr, actions: AuthActions) {
    val code = remember(step.link) { qr(step.link) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Heading("Sign in with a QR code", "On a phone that's already signed in, open Telegram, then Settings, Devices, Link desktop device.")
        // Scanners need dark on light, whatever the theme.
        Image(
            code.asImageBitmap(), "QR code for signing in",
            Modifier.background(Color.White, MaterialTheme.shapes.extraLarge).padding(24.dp).size(232.dp), filterQuality = FilterQuality.None,
        )
        StartOver(actions, "Use a phone number instead")
    }
}

@Composable
private fun StartOver(actions: AuthActions, label: String = "Use another number") =
    TextButton(actions.startOver, Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(label) }

private fun qr(text: String): Bitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0))
    val pixels = IntArray(matrix.width * matrix.height) { if (matrix[it % matrix.width, it / matrix.width]) 0xFF1C1B19.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}
