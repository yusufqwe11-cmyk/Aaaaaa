package com.axion.assistant.ui

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.axion.assistant.widget.AxionAppsWidget
import com.axion.assistant.widget.AxionBatteryWidget
import com.axion.assistant.widget.AxionDateWidget
import com.axion.assistant.widget.AxionHubWidget
import com.axion.assistant.widget.AxionQuoteWidget
import com.axion.assistant.widget.AxionVoiceWidget

private val WIDGET_OPTIONS: List<Pair<String, Class<out AppWidgetProvider>>> = listOf(
    "AXION kartı" to AxionHubWidget::class.java,
    "Ses kutusu" to AxionVoiceWidget::class.java,
    "Tarih ve hava" to AxionDateWidget::class.java,
    "Günün sözü" to AxionQuoteWidget::class.java,
    "Pil" to AxionBatteryWidget::class.java,
    "Hızlı erişim" to AxionAppsWidget::class.java
)

/** Sürüm bilgisi ve widget ekleme düğmeleri. */
@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AxionSurface,
        title = { Text("AXION", color = AxionWhite, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Sürüm: ${versionText(context)}", color = AxionGray, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(12.dp))
                Text("Ana ekrana widget ekle:", color = AxionWhite, fontSize = 14.sp)
                WIDGET_OPTIONS.forEach { (label, provider) ->
                    TextButton(onClick = {
                        message = if (requestPin(context, provider)) {
                            "Ana ekrana ekleme penceresi açıldı."
                        } else {
                            "Bu telefon doğrudan eklemeyi desteklemiyor. Ana ekranda boş bir yere uzun basıp Widget'lar bölümünden AXION'ı seçin."
                        }
                    }) {
                        Text(label, color = AxionWhite)
                    }
                }
                if (message.isNotBlank()) {
                    Text(message, color = AxionGray, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat", color = AxionWhite) }
        }
    )
}

private fun requestPin(context: Context, provider: Class<out AppWidgetProvider>): Boolean {
    val manager = AppWidgetManager.getInstance(context)
    if (!manager.isRequestPinAppWidgetSupported) return false
    return manager.requestPinAppWidget(ComponentName(context, provider), null, null)
}

@Suppress("DEPRECATION")
private fun versionText(context: Context): String =
    try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "${info.versionName} (${info.versionCode})"
    } catch (e: Exception) {
        "bilinmiyor"
    }
