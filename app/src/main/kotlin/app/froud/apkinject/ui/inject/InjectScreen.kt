package app.froud.apkinject.ui.inject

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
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
import app.froud.apkinject.core.util.Formatter
import app.froud.apkinject.domain.model.InstallResult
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
fun InjectScreen(
    path: String,
    packageName: String,
    installed: Boolean,
    onClose: () -> Unit,
    onOpenFileManager: () -> Unit,
) {
    val context = LocalContext.current
    val container = (context.applicationContext as InjectApkApp).container
    val viewModel: InjectViewModel = viewModel(
        factory = InjectViewModel.factory(container, path, packageName, installed),
        key = "inject-$path",
    )
    val state by viewModel.state.collectAsState()

    LaunchedEffect(path) { viewModel.start() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 18.dp),
    ) {
        Spacer(Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Kembali",
                tint = TextPrimary,
                modifier = Modifier
                    .size(26.dp)
                    .clickable(onClick = onClose),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Proses Inject", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (installed) "Aplikasi terinstall" else "File APK",
                    color = TextSecondary,
                    fontSize = 12.sp,
                )
            }
            if (state.running) {
                CircularProgressIndicator(color = Accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            }
        }

        Spacer(Modifier.height(14.dp))

        CardSurface {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Android, contentDescription = null, tint = Accent)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        state.report?.packageName?.ifBlank { packageName } ?: packageName.ifBlank { File(path).name },
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                    Text(
                        path.substringAfterLast('/'),
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        CardSurface {
            ProgressTimeline(steps = state.steps)
        }

        state.report?.let { report ->
            Spacer(Modifier.height(14.dp))
            CardSurface {
                Text("Hasil Analisis", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                InfoLine("ABI", report.abiInfo.summary)
                InfoLine("Dex", "${report.dexFiles.size} file · ${report.classCount} kelas · ${report.methodCount} metode")
                InfoLine("Temuan", if (report.findings.isEmpty()) "tidak ada" else "${report.findings.size} temuan")
                report.findings.take(4).forEach { finding ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "• ${finding.title}: ${finding.signature}",
                        color = Warning,
                        fontSize = 12.sp,
                    )
                }
            }

            val crashed = state.capture?.crashed == true
            if (!state.running && report.findings.isEmpty() && !crashed) {
                Spacer(Modifier.height(14.dp))
                CardSurface {
                    Text(
                        "Penyebab crash tidak ditemukan",
                        color = Warning,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Analisis statis tidak menemukan ketidakcocokan ABI, dex, manifest, maupun SDK, " +
                            "dan logcat tidak memuat FATAL EXCEPTION. Laporan tetap disimpan sebagai bukti; " +
                            "tutup tab ini lalu jalankan ulang aplikasi target saat crash terjadi.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        state.capture?.let { capture ->
            Spacer(Modifier.height(14.dp))
            CardSurface {
                Text("Logcat", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                InfoLine("Durasi", Formatter.duration(capture.durationMs))
                InfoLine("FATAL EXCEPTION", if (capture.crashed) "ya" else "tidak")
                Spacer(Modifier.height(8.dp))
                Text(
                    capture.lines.takeLast(25).joinToString("\n").ifBlank { "(tidak ada baris)" },
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 25,
                )
            }
        }

        state.reportFile?.let { file ->
            Spacer(Modifier.height(14.dp))
            CardSurface {
                Text("Laporan tersimpan", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Text(file.absolutePath, color = Accent, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Folder: InjectApk-Results/",
                    color = TextSecondary,
                    fontSize = 11.sp,
                )
            }
        }

        state.rebuilt?.let { apk ->
            Spacer(Modifier.height(14.dp))
            CardSurface {
                Text("APK hasil rebuild", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(apk.absolutePath, color = TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Ditandatangani ulang. Uninstall aplikasi asli sebelum memasang.",
                    color = Warning,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    text = "Pasang sekarang",
                    enabled = !state.running,
                    onClick = { viewModel.installNow(apk) },
                )
            }
        }

        (state.install as? InstallResult.NeedsConfirmation)?.let { pending ->
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = "Buka installer",
                onClick = { context.startActivity(pending.intent) },
            )
        }

        (state.install as? InstallResult.Failure)?.let { failure ->
            Spacer(Modifier.height(14.dp))
            CardSurface {
                Text("Instalasi gagal", color = Danger, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(failure.reason, color = TextSecondary, fontSize = 12.sp)
            }
        }

        state.error?.let { error ->
            Spacer(Modifier.height(14.dp))
            CardSurface {
                Text("Proses berhenti", color = Danger, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(error, color = TextSecondary, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(18.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(modifier = Modifier.weight(1f)) {
                PrimaryButton(
                    text = if (state.running) "Memproses…" else "Tutup tab",
                    enabled = !state.running,
                    onClick = onClose,
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                PrimaryButton(
                    text = "File Manager",
                    icon = Icons.Filled.Folder,
                    onClick = onOpenFileManager,
                )
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(110.dp))
        Text(value, color = TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}
