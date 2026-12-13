package app.froud.apkinject.ui.antisplit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.froud.apkinject.InjectApkApp
import app.froud.apkinject.ui.components.CardSurface
import app.froud.apkinject.ui.components.PrimaryButton
import app.froud.apkinject.ui.components.ProgressTimeline
import app.froud.apkinject.ui.theme.Accent
import app.froud.apkinject.ui.theme.Bg
import app.froud.apkinject.ui.theme.Danger
import app.froud.apkinject.ui.theme.SurfaceVariant
import app.froud.apkinject.ui.theme.TextPrimary
import app.froud.apkinject.ui.theme.TextSecondary
import app.froud.apkinject.ui.theme.Warning
import java.io.File

@Composable
fun AntisplitScreen(modifier: Modifier = Modifier, initialPath: String = "") {
    val context = LocalContext.current
    val container = (context.applicationContext as InjectApkApp).container
    val viewModel: AntisplitViewModel = viewModel(factory = AntisplitViewModel.factory(container))
    val state by viewModel.state.collectAsState()

    androidx.compose.runtime.LaunchedEffect(initialPath) {
        if (initialPath.isNotBlank()) {
            val file = File(initialPath)
            if (file.exists()) viewModel.setBase(file)
        }
    }

    val basePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        copyToCache(context, uri)?.let { viewModel.setBase(it) }
    }
    val splitPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val files = uris.mapNotNull { copyToCache(context, it) }
        viewModel.addSplits(files)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp),
    ) {
        Spacer(Modifier.height(18.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Shield, contentDescription = null, tint = Accent)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Antisplit", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Gabungkan base APK dengan configuration split", color = TextSecondary, fontSize = 12.sp)
            }
            Spacer(Modifier.weight(1f))
            if (state.running) {
                CircularProgressIndicator(color = Accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            }
        }

        Spacer(Modifier.height(16.dp))

        CardSurface {
            Text("Base APK", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                state.base?.name ?: "Belum dipilih",
                color = if (state.base == null) TextSecondary else Accent,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                text = "Pilih base APK",
                icon = Icons.Filled.Description,
                enabled = !state.running,
                onClick = { basePicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) },
            )
        }

        Spacer(Modifier.height(12.dp))

        CardSurface {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Configuration split", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.weight(1f))
                Text("${state.splits.size}", color = TextSecondary, fontSize = 12.sp)
            }
            Spacer(Modifier.height(8.dp))
            state.splits.forEach { split ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        split.name,
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "hapus",
                        color = Danger,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { viewModel.removeSplit(split) }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                text = "Tambah split",
                icon = Icons.Filled.Add,
                enabled = !state.running,
                onClick = { splitPicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) },
            )
        }

        Spacer(Modifier.height(12.dp))

        PrimaryButton(
            text = if (state.running) "Memproses…" else "Gabungkan dan tandatangani",
            enabled = !state.running && state.base != null && state.splits.isNotEmpty(),
            onClick = viewModel::merge,
        )

        if (state.steps.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            CardSurface { ProgressTimeline(state.steps) }
        }

        state.error?.let {
            Spacer(Modifier.height(12.dp))
            CardSurface {
                Text("Gagal", color = Danger, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(it, color = TextSecondary, fontSize = 12.sp)
            }
        }

        state.output?.let { output ->
            Spacer(Modifier.height(12.dp))
            CardSurface {
                Text("Hasil", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(output.absolutePath, color = Accent, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(6.dp))
                Text("ABI: ${state.mergedAbis.joinToString().ifBlank { "-" }}", color = TextSecondary, fontSize = 11.sp)
                if (state.skipped.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    state.skipped.take(4).forEach {
                        Text("• $it", color = Warning, fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                PrimaryButton(text = "Pasang hasil", enabled = !state.running, onClick = viewModel::install)
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

private fun copyToCache(context: android.content.Context, uri: android.net.Uri): File? = runCatching {
    val display = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()
    val name = display ?: uri.lastPathSegment?.substringAfterLast('/') ?: "split.apk"
    val directory = File(context.cacheDir, "splits").apply { mkdirs() }
    var target = File(directory, name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
    var index = 1
    while (target.exists() && target.length() > 0) {
        target = File(directory, "${target.nameWithoutExtension}-${index++}.apk")
    }
    context.contentResolver.openInputStream(uri).use { input ->
        requireNotNull(input)
        target.outputStream().use { output -> input.copyTo(output) }
    }
    target
}.getOrNull()

@Suppress("unused")
private fun filesSummary(files: List<File>): String = files.joinToString { it.name }
