package app.froud.apkinject.ui.home

import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.froud.apkinject.InjectApkApp
import app.froud.apkinject.R
import app.froud.apkinject.core.util.Formatter
import app.froud.apkinject.data.apk.ApkOpener
import app.froud.apkinject.data.apk.InstalledAppSource
import app.froud.apkinject.ui.components.BottomSheetPicker
import app.froud.apkinject.ui.components.CardSurface
import app.froud.apkinject.ui.components.PickerOption
import app.froud.apkinject.ui.components.PrimaryButton
import app.froud.apkinject.ui.theme.Accent
import app.froud.apkinject.ui.theme.Bg
import app.froud.apkinject.ui.theme.Outline
import app.froud.apkinject.ui.theme.SurfaceVariant
import app.froud.apkinject.ui.theme.TextPrimary
import app.froud.apkinject.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onPickApkFile: (String) -> Unit,
    onPickInstalled: (String, String) -> Unit,
    onHistory: () -> Unit,
    onAbout: () -> Unit,
    onSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val container = (context.applicationContext as InjectApkApp).container
    val opener = remember { ApkOpener(context) }
    val scope = rememberCoroutineScope()

    var showSourceSheet by remember { mutableStateOf(false) }
    var showInstalledSheet by remember { mutableStateOf(false) }
    var installedApps by remember { mutableStateOf<List<InstalledAppSource.Entry>>(emptyList()) }
    var installedLoading by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val name = withContext(Dispatchers.IO) { displayName(context, uri) }
            val file = withContext(Dispatchers.IO) { opener.materialize(uri, name) }
            if (file == null) {
                message = "Berkas tidak dapat dibaca"
            } else {
                onPickApkFile(file.absolutePath)
            }
        }
    }

    val installedSource = remember { InstalledAppSource(context, container.shell) }

    LaunchedEffect(showInstalledSheet) {
        if (showInstalledSheet && installedApps.isEmpty()) {
            installedLoading = true
            installedApps = withContext(Dispatchers.IO) { installedSource.listLaunchable() }
            installedLoading = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Bg)
            .padding(horizontal = 18.dp),
    ) {
        Spacer(Modifier.height(18.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_logo),
                contentDescription = null,
                modifier = Modifier.size(52.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row {
                    Text("Inject", color = TextPrimary, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    Text("Apk", color = Accent, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    stringResource(R.string.app_tagline),
                    color = Accent,
                    fontSize = 12.sp,
                )
            }
            Icon(
                Icons.Filled.Settings,
                contentDescription = "Pengaturan",
                tint = TextSecondary,
                modifier = Modifier
                    .size(26.dp)
                    .clickable(onClick = onSettings),
            )
        }

        Spacer(Modifier.height(20.dp))

        CardSurface(onClick = { showSourceSheet = true }) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(R.drawable.ic_logo),
                    contentDescription = null,
                    modifier = Modifier.size(96.dp).background(Color.Transparent),
                )
                Box(
                    modifier = Modifier
                        .padding(start = 52.dp, top = 52.dp)
                        .size(26.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Bg, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.add_apk_title),
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.add_apk_subtitle),
                color = TextSecondary,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = stringResource(R.string.pick_apk),
                icon = Icons.Filled.Add,
                onClick = { showSourceSheet = true },
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SmallCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.History,
                title = stringResource(R.string.history_title),
                subtitle = stringResource(R.string.history_subtitle),
                onClick = onHistory,
            )
            SmallCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.Info,
                title = stringResource(R.string.about_title),
                subtitle = stringResource(R.string.about_subtitle),
                onClick = onAbout,
            )
        }

        Spacer(Modifier.weight(1f))

        message?.let {
            Text(it, color = TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(1.dp).background(Outline))
                Text(
                    "  InjectApk  ",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Box(Modifier.weight(1f).height(1.dp).background(Outline))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "v1.0.0",
            color = Accent,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Text(
            stringResource(R.string.app_footer),
            color = TextSecondary,
            fontSize = 11.sp,
            letterSpacing = 1.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
    }

    if (showSourceSheet) {
        BottomSheetPicker(
            title = stringResource(R.string.pick_file_type_title),
            subtitle = stringResource(R.string.pick_file_type_subtitle),
            options = listOf(
                PickerOption(
                    title = stringResource(R.string.installed_app_title),
                    subtitle = stringResource(R.string.installed_app_subtitle),
                    icon = Icons.Filled.Android,
                    onClick = {
                        showSourceSheet = false
                        showInstalledSheet = true
                    },
                ),
                PickerOption(
                    title = stringResource(R.string.apk_file_title),
                    subtitle = stringResource(R.string.apk_file_subtitle),
                    icon = Icons.Filled.Description,
                    onClick = {
                        showSourceSheet = false
                        filePicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream"))
                    },
                ),
            ),
            onDismiss = { showSourceSheet = false },
        )
    }

    if (showInstalledSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val filtered = remember(query, installedApps) {
            if (query.isBlank()) installedApps
            else installedApps.filter {
                it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showInstalledSheet = false },
            sheetState = sheetState,
            containerColor = app.froud.apkinject.ui.theme.Surface,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text("Apk Terinstall", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Cari aplikasi", color = TextSecondary) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextSecondary) },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                if (installedLoading) {
                    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Accent)
                    }
                } else {
                    LazyColumn(modifier = Modifier.height(400.dp)) {
                        items(filtered, key = { it.packageName }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showInstalledSheet = false
                                        scope.launch {
                                            val file = withContext(Dispatchers.IO) {
                                                installedSource.exportApk(app.packageName, java.io.File(context.cacheDir, "installed"))
                                            }
                                            if (file == null) {
                                                message = "APK ${app.label} tidak dapat diekspor"
                                            } else {
                                                onPickInstalled(app.packageName, file.absolutePath)
                                            }
                                        }
                                    }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SurfaceVariant),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Filled.Android, contentDescription = null, tint = Accent)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(app.label, color = TextPrimary, fontSize = 14.sp)
                                    Text(app.packageName, color = TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SmallCard(
    modifier: Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceVariant)
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(10.dp))
        Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(subtitle, color = TextSecondary, fontSize = 11.sp)
    }
}

private fun displayName(context: android.content.Context, uri: android.net.Uri): String? =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

@Suppress("unused")
private fun sizeLabel(bytes: Long): String = Formatter.bytes(bytes)
