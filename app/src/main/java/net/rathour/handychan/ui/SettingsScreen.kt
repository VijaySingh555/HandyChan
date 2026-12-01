package net.rathour.handychan.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import net.rathour.handychan.BuildConfig
import net.rathour.handychan.data.Settings

@Composable
private fun SCard(title: String, help: String? = null, content: @Composable () -> Unit) {
    val hc = LocalHC.current
    HcCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(
                    text = title,
                    color = hc.text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = hc.titleFont
                )
                if (help != null) {
                    Text(text = help, color = hc.text2, fontSize = 12.5.sp)
                }
            }
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, help: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val hc = LocalHC.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(text = title, color = hc.text, fontSize = 15.sp)
            if (help != null) Text(text = help, color = hc.text2, fontSize = 12.5.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SettingsScreen() {
    val hc = LocalHC.current
    val ctx = LocalContext.current
    val pickFolder = rememberFolderPicker()

    Column(
        Modifier
            .fillMaxSize()
            .background(hc.bg)
            .statusBarsPadding()
    ) {
        BrandHeader(status = "Settings")
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SCard("Appearance") {
                Segmented(
                    options = listOf(
                        "system" to "Device", "light" to "Light", "dark" to "Dark",
                        "mellow" to "Mellow", "oled" to "OLED"
                    ),
                    selected = Settings.theme,
                    onSelect = { Settings.theme = it }
                )
                Column {
                    Text("Post text size: ${Settings.postTextSize}", color = hc.text, fontSize = 15.sp)
                    Slider(
                        value = Settings.postTextSize.toFloat(),
                        onValueChange = { Settings.postTextSize = it.toInt().coerceIn(12, 22) },
                        valueRange = 12f..22f,
                        steps = 9
                    )
                }
            }

            SCard("Boards") {
                SwitchRow(
                    title = "Show adult boards",
                    help = "Lists boards marked as not safe for work. Hidden by default.",
                    checked = Settings.showNsfw,
                    onChange = { Settings.showNsfw = it }
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Catalogue columns", color = hc.text, fontSize = 15.sp)
                    Segmented(
                        options = listOf("1" to "1", "2" to "2", "3" to "3", "4" to "4"),
                        selected = Settings.catalogColumns.toString(),
                        onSelect = { Settings.catalogColumns = it.toInt() }
                    )
                }
            }

            SCard("Media") {
                SwitchRow("Play videos automatically", null, Settings.videoAutoplay) { Settings.videoAutoplay = it }
                SwitchRow("Loop videos", null, Settings.videoLoop) { Settings.videoLoop = it }
                SwitchRow("Start videos muted", null, Settings.videoMuted) { Settings.videoMuted = it }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Gallery columns", color = hc.text, fontSize = 15.sp)
                    Segmented(
                        options = listOf("2" to "2", "3" to "3", "4" to "4", "5" to "5"),
                        selected = Settings.galleryColumns.toString(),
                        onSelect = { Settings.galleryColumns = it.toInt() }
                    )
                }
            }

            SCard(
                "Downloads",
                "Files go into the folder you choose, inside the subfolder below. With no folder chosen, images go to Pictures and videos to Movies."
            ) {
                Column {
                    Text("Folder", color = hc.text2, fontSize = 12.5.sp)
                    Text(folderLabel(), color = hc.text, fontSize = 15.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(text = "Choose folder", onClick = pickFolder)
                    if (Settings.dlTreeUri.isNotEmpty()) {
                        PillButton(text = "Use default", onClick = { Settings.dlTreeUri = "" })
                    }
                }
                OutlinedTextField(
                    value = Settings.dlSubfolder,
                    onValueChange = { Settings.dlSubfolder = it },
                    label = { Text("Subfolder") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                SwitchRow(
                    title = "Folder for each thread",
                    help = "Adds the board and thread number inside the subfolder.",
                    checked = Settings.dlThreadFolders,
                    onChange = { Settings.dlThreadFolders = it }
                )
                SwitchRow(
                    title = "Keep original file names",
                    help = "Names look like 1700000000000_original-name.jpg. Off gives 1700000000000.jpg.",
                    checked = Settings.dlOriginalNames,
                    onChange = { Settings.dlOriginalNames = it }
                )
            }

            SCard(
                "Background downloads",
                "Some phones stop apps that run in the background. If a long download is cut off, set this app to Unrestricted."
            ) {
                PillButton(text = "Open battery settings", onClick = { openBatterySettings(ctx) })
            }

            SCard("Storage") {
                PillButton(
                    text = "Clear image cache",
                    onClick = {
                        ctx.imageLoader.diskCache?.clear()
                        ctx.imageLoader.memoryCache?.clear()
                        Toast.makeText(ctx, "Image cache cleared", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            SCard("About", "An unofficial read-only reader for 4chan boards. Not affiliated with 4chan.") {}

            Spacer(Modifier.height(4.dp))
            Text(
                text = "HandyChan v" + BuildConfig.VERSION_NAME + " (" + AppInfo.BUILD_DATE + ")",
                color = hc.text2,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun openBatterySettings(ctx: Context) {
    try {
        ctx.startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    } catch (e: Exception) {
        try {
            val i = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            i.data = Uri.fromParts("package", ctx.packageName, null)
            ctx.startActivity(i)
        } catch (e2: Exception) {
            Toast.makeText(ctx, "Could not open settings.", Toast.LENGTH_SHORT).show()
        }
    }
}
