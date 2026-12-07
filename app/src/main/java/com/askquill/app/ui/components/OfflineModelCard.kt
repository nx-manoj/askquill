package com.askquill.app.ui.components

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.askquill.app.ai.ModelStatus
import com.askquill.app.ai.OfflineModel
import com.askquill.app.ui.theme.QuillInkSecondary

@Composable
fun OfflineModelCard(model: OfflineModel, status: ModelStatus) {
    val context = LocalContext.current
    val total = Formatter.formatShortFileSize(context, OfflineModel.DOWNLOAD_BYTES)
    var wifiOnly by rememberSaveable { mutableStateOf(true) }
    val active = status is ModelStatus.Downloading || status == ModelStatus.Checking

    Surface(color = Color.White, shape = RoundedCornerShape(22.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Offline AI", style = MaterialTheme.typography.titleMedium)
            Text(
                text = when (status) {
                    ModelStatus.Installed -> "${OfflineModel.MODEL_LABEL} · $total on this device"
                    ModelStatus.Unsupported -> "Offline AI requires a 64-bit Android device."
                    else -> "Download once to explain and compare words on this device."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = QuillInkSecondary
            )
            when (status) {
                is ModelStatus.Downloading -> {
                    val received = Formatter.formatShortFileSize(context, status.bytes)
                    Text("Downloading $received of $total", style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(
                        progress = { (status.bytes.toFloat() / OfflineModel.DOWNLOAD_BYTES).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                ModelStatus.Checking -> {
                    Text("Verifying model…", style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is ModelStatus.Failed -> Text(status.message, color = MaterialTheme.colorScheme.error)
                else -> Unit
            }

            if (status == ModelStatus.Installed) {
                TextButton(onClick = model::remove) { Text("Remove model") }
            } else if (active) {
                TextButton(onClick = model::cancelDownload) { Text("Cancel download") }
            } else if (status != ModelStatus.Unsupported) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Wi-Fi only")
                    Switch(
                        checked = wifiOnly,
                        onCheckedChange = { wifiOnly = it },
                        modifier = Modifier.semantics { contentDescription = "Wi-Fi only" }
                    )
                }
                Button(onClick = { model.download(wifiOnly) }) {
                    Text(
                        if (status is ModelStatus.Missing && status.partialBytes > 0) {
                            "Resume download · $total"
                        } else {
                            "Download offline AI · $total"
                        }
                    )
                }
            }
        }
    }
}
