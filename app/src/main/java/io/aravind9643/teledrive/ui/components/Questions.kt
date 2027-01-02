package io.aravind9643.teledrive.ui.components

import io.aravind9643.teledrive.app.Question
import io.aravind9643.teledrive.data.repository.transfer.DataChoice
import io.aravind9643.teledrive.data.repository.transfer.NameChoice
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.format.formatFileSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun QuestionDialog(question: Question) = when (question) {
    is Question.SameNames -> {
        val names = question.names
        AlertDialog(
            onDismissRequest = { question.answer(null) },
            icon = { Icon(Icons.Rounded.FileCopy, null) },
            title = { Text(if (names.size == 1) "This name is taken" else "${names.size} names are taken") },
            text = {
                Text(
                    names.take(3).joinToString("\n") + (if (names.size > 3) "\nand ${names.size - 3} more" else "") +
                        "\n\nA replaced file waits in the trash, so you can go back to it.",
                )
            },
            confirmButton = {
                Column(Modifier.fillMaxWidth()) {
                    Button({ question.answer(NameChoice.KEEP_BOTH) }, Modifier.fillMaxWidth()) { Text("Keep both") }
                    FilledTonalButton({ question.answer(NameChoice.REPLACE) }, Modifier.fillMaxWidth().padding(top = 4.dp)) { Text("Replace") }
                    TextButton({ question.answer(NameChoice.SKIP) }, Modifier.fillMaxWidth()) { Text(if (names.size == 1) "Don't upload it" else "Leave these out") }
                }
            },
        )
    }
    is Question.MobileData -> AlertDialog(
        onDismissRequest = { question.answer(null) },
        icon = { Icon(Icons.Rounded.SignalCellularAlt, null) },
        title = { Text("Use ${formatFileSize(question.bytes)} of mobile data?") },
        text = { Text("You're not on Wi-Fi. TeleDrive can start by itself when you are.") },
        confirmButton = {
            Column(Modifier.fillMaxWidth()) {
                Button({ question.answer(DataChoice.WAIT_FOR_WIFI) }, Modifier.fillMaxWidth()) { Text("Wait for Wi-Fi") }
                FilledTonalButton({ question.answer(DataChoice.NOW) }, Modifier.fillMaxWidth().padding(top = 4.dp)) { Text("Start now") }
                TextButton({ question.answer(DataChoice.CANCEL) }, Modifier.fillMaxWidth()) { Text("Cancel") }
            }
        },
    )
}
