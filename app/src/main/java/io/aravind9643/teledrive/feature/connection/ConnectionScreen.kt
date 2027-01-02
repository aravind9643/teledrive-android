package io.aravind9643.teledrive.feature.connection

import io.aravind9643.teledrive.app.Load
import io.aravind9643.teledrive.data.repository.network.ProxySpec
import io.aravind9643.teledrive.data.repository.network.SavedProxy
import io.aravind9643.teledrive.ui.components.Group
import io.aravind9643.teledrive.ui.components.ScrollColumn
import io.aravind9643.core.ui.components.CorePage
import io.aravind9643.core.ui.components.EmptyState
import io.aravind9643.core.ui.components.ActionRow
import io.aravind9643.core.ui.components.ConfirmDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

class ProxyActions(
    val add: (ProxySpec) -> Unit = {}, val use: (SavedProxy?) -> Unit = {}, val remove: (SavedProxy) -> Unit = {},
    val ping: suspend (SavedProxy) -> Int? = { null }, val retry: () -> Unit = {},
)

@Composable
fun ConnectionScreen(proxies: Load<List<SavedProxy>>, onBack: () -> Unit, actions: ProxyActions) {
    var adding by remember { mutableStateOf(false) }
    CorePage("Connection", onBack) { padding ->
        ScrollColumn(padding) {
            Text(
                "Where a network blocks Telegram, a proxy can carry the traffic. What you store stays encrypted on the way, but whoever runs the proxy can see that you use Telegram.",
                Modifier.padding(bottom = 16.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when (proxies) {
                Load.Busy -> LoadingIndicator(Modifier.padding(48.dp).size(56.dp).align(Alignment.CenterHorizontally))
                is Load.Failed -> EmptyState(Icons.Rounded.Warning, "That didn't work", proxies.reason, action = "Try again", onAction = actions.retry, fill = false)
                is Load.Ready -> Group {
                    val list = proxies.value
                    val rows = list.size + 2
                    ActionRow(null, "Connect directly", 0, rows, leading = { RadioButton(list.none { it.enabled }, null) }) { actions.use(null) }
                    list.forEachIndexed { index, proxy ->
                        val delay by produceState<String?>(null, proxy.id) { value = actions.ping(proxy)?.let { "$it ms" } ?: "doesn't answer" }
                        ActionRow(null, proxy.title, index + 1, rows, subtitle = "${proxy.kind}, ${delay ?: "testing"}", leading = { RadioButton(proxy.enabled, null) }, trailing = { IconButton({ actions.remove(proxy) }) { Icon(Icons.Rounded.Delete, "Remove ${proxy.title}") } }) { actions.use(proxy) }
                    }
                    ActionRow(null, "Add a proxy", rows - 1, rows, subtitle = "Paste a link, or type its address", leading = { Icon(Icons.Rounded.Add, null) }) { adding = true }
                }
            }
        }
    }
    if (adding) AddProxyDialog({ adding = false }, actions.add)
}

@Composable
private fun AddProxyDialog(onClose: () -> Unit, onAdd: (ProxySpec) -> Unit) {
    var telegram by remember { mutableStateOf(true) }
    var server by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val spec = ProxySpec(server.trim(), port.toIntOrNull() ?: 0, if (telegram) secret.trim() else null, user, password)
    AlertDialog(
        onDismissRequest = onClose,
        icon = { Icon(Icons.Rounded.VpnLock, null) },
        title = { Text("Add a proxy") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(telegram, { telegram = true }, { Text("MTProto") })
                    FilterChip(!telegram, { telegram = false }, { Text("SOCKS5") })
                }
                OutlinedTextField(
                    server,
                    { text ->
                        // A whole link fills in everything at once.
                        val link = ProxySpec.parse(text)
                        if (link == null) server = text else {
                            telegram = link.secret != null
                            server = link.server
                            port = "${link.port}"
                            secret = link.secret.orEmpty()
                            user = link.user
                            password = link.password
                        }
                    },
                    Modifier.fillMaxWidth(), label = { Text("Link or server") }, singleLine = true,
                )
                OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5) }, Modifier.fillMaxWidth(), label = { Text("Port") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                if (telegram) OutlinedTextField(secret, { secret = it }, Modifier.fillMaxWidth(), label = { Text("Secret") }, singleLine = true)
                else {
                    OutlinedTextField(user, { user = it }, Modifier.fillMaxWidth(), label = { Text("Username, if it has one") }, singleLine = true)
                    OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Password, if it has one") }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                }
            }
        },
        confirmButton = { Button({ onClose(); onAdd(spec) }, enabled = spec.isValid && (!telegram || secret.isNotBlank())) { Text("Add and use") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
}

/** A link from outside only ever proposes a proxy. */
@Composable
fun ProxyOffer(spec: ProxySpec, onClose: () -> Unit, onAdd: (ProxySpec) -> Unit) = ConfirmDialog(
    "Use this proxy?",
    "${spec.kind} at ${spec.server}, port ${spec.port}.\n\nWhoever runs it can see that you use Telegram, but not your files. Add it only if you trust where the link came from.",
    "Add and use", onClose,
) { onAdd(spec) }
