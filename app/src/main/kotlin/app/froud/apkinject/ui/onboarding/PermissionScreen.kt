package app.froud.apkinject.ui.onboarding

import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.froud.apkinject.InjectApkApp
import app.froud.apkinject.R
import app.froud.apkinject.core.permission.PermissionCoordinator
import app.froud.apkinject.core.permission.ShizukuPermissionGate
import app.froud.apkinject.ui.components.CardSurface
import app.froud.apkinject.ui.components.PrimaryButton
import app.froud.apkinject.ui.components.Separator
import app.froud.apkinject.ui.theme.Accent
import app.froud.apkinject.ui.theme.Bg
import app.froud.apkinject.ui.theme.Danger
import app.froud.apkinject.ui.theme.TextPrimary
import app.froud.apkinject.ui.theme.TextSecondary
import androidx.compose.foundation.background
import rikka.shizuku.Shizuku

@Composable
fun PermissionScreen(onContinue: () -> Unit) {
    val context = LocalContext.current
    val container = (context.applicationContext as InjectApkApp).container
    val permissions = remember { PermissionCoordinator(context) }
    val shizuku = remember { container.shizukuGate }

    var notifications by remember { mutableStateOf(permissions.notificationsGranted()) }
    var storage by remember { mutableStateOf(permissions.storageGranted()) }
    var background by remember { mutableStateOf(permissions.backgroundGranted()) }
    var shizukuState by remember { mutableStateOf(shizuku.state(context)) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        notifications = permissions.notificationsGranted()
        storage = permissions.storageGranted()
        background = permissions.backgroundGranted()
        shizukuState = shizuku.state(context)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == ShizukuPermissionGate.REQUEST_CODE) {
                statusMessage = if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    "Izin Shizuku diberikan"
                } else {
                    "Izin Shizuku ditolak"
                }
                refresh()
            }
        }
        runCatching { Shizuku.addRequestPermissionResultListener(permissionListener) }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { Shizuku.removeRequestPermissionResultListener(permissionListener) }
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refresh() }

    fun requestNotifications() {
        val permission = permissions.notificationPermission()
        if (permission != null) {
            notificationLauncher.launch(permission)
        } else {
            statusMessage = "Notifikasi sudah aktif sejak pemasangan"
            refresh()
        }
    }

    fun requestStorage() {
        val runtime = permissions.storagePermission()
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> runCatching {
                context.startActivity(permissions.allFilesIntent())
            }.onFailure {
                context.startActivity(permissions.appSettingsIntent())
            }
            runtime != null -> notificationLauncher.launch(runtime)
            else -> refresh()
        }
    }

    fun requestBackground() {
        runCatching { context.startActivity(permissions.batteryIntent()) }
            .onFailure { context.startActivity(permissions.appSettingsIntent()) }
    }

    fun requestShizuku() {
        when (shizukuState) {
            ShizukuPermissionGate.State.ACTIVE -> Unit
            ShizukuPermissionGate.State.NOT_INSTALLED -> statusMessage =
                "Shizuku belum terpasang. Pasang Shizuku lalu jalankan lewat wireless debugging."
            ShizukuPermissionGate.State.NOT_RUNNING -> {
                val launched = shizuku.requestPermission(ShizukuPermissionGate.REQUEST_CODE)
                if (!launched) {
                    statusMessage = "Shizuku belum berjalan. Jalankan aplikasi Shizuku terlebih dahulu."
                }
            }
        }
        refresh()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(20.dp),
    ) {
        Text("Izin Akses", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "InjectApk memerlukan izin berikut agar proses analisis dan laporan berjalan stabil.",
            color = TextSecondary,
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(18.dp))

        PermissionRow(
            title = "Notifikasi",
            subtitle = if (Build.VERSION.SDK_INT >= 33) "POST_NOTIFICATIONS (runtime)" else "Aktif sejak pemasangan (API 28–32)",
            granted = notifications,
            actionLabel = "Izinkan",
            onAction = ::requestNotifications,
        )
        Spacer(Modifier.height(10.dp))
        PermissionRow(
            title = "Penyimpanan",
            subtitle = if (Build.VERSION.SDK_INT >= 30) "Akses semua file untuk /InjectApk-Results/" else "WRITE_EXTERNAL_STORAGE",
            granted = storage,
            actionLabel = "Izinkan",
            onAction = ::requestStorage,
        )
        Spacer(Modifier.height(10.dp))
        PermissionRow(
            title = "Latar Belakang",
            subtitle = "Agar proses tidak dihentikan sistem",
            granted = background,
            actionLabel = "Atur",
            onAction = ::requestBackground,
        )
        Spacer(Modifier.height(10.dp))
        PermissionRow(
            title = "Shizuku",
            subtitle = when (shizukuState) {
                ShizukuPermissionGate.State.ACTIVE -> "Aktif — pm, logcat, installer"
                ShizukuPermissionGate.State.NOT_RUNNING -> "Belum berjalan / izin belum diberikan"
                ShizukuPermissionGate.State.NOT_INSTALLED -> "Tidak terpasang"
            },
            granted = shizukuState == ShizukuPermissionGate.State.ACTIVE,
            actionLabel = "Minta izin",
            onAction = ::requestShizuku,
        )

        statusMessage?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = TextSecondary, fontSize = 12.sp)
        }

        Spacer(Modifier.height(20.dp))
        PrimaryButton(text = "Lanjutkan", onClick = onContinue)
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
            Text("Lewati (mode terbatas)", color = TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    CardSurface {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(subtitle, color = TextSecondary, fontSize = 12.sp)
            }
            Text(
                text = if (granted) "Aktif" else "Belum",
                color = if (granted) Accent else Danger,
                fontSize = 12.sp,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
        if (!granted) {
            Separator()
            TextButton(onClick = onAction) {
                Text(actionLabel, color = Accent)
            }
        }
    }
}
