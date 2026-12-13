package app.froud.apkinject.ui.filemanager

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.froud.apkinject.ui.theme.Accent
import app.froud.apkinject.ui.theme.Bg
import app.froud.apkinject.ui.theme.Outline
import app.froud.apkinject.ui.theme.SurfaceVariant
import app.froud.apkinject.ui.theme.TextPrimary
import app.froud.apkinject.ui.theme.TextSecondary
import java.io.File

@Composable
fun FileManagerScreen(
    modifier: Modifier = Modifier,
    onOpenInject: (String) -> Unit = {},
    onOpenAntisplit: (String) -> Unit = {},
) {
    val viewModel: FileManagerViewModel = viewModel(factory = FileManagerViewModel.factory())
    val state by viewModel.state.collectAsState()
    var actionTarget by remember { mutableStateOf<File?>(null) }

    Column(modifier = modifier.fillMaxSize().background(Bg)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("File Manager", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Dua panel, satu perangkat", color = TextSecondary, fontSize = 11.sp)
            }
            Icon(
                Icons.Filled.Refresh,
                contentDescription = "Muat ulang",
                tint = TextSecondary,
                modifier = Modifier
                    .size(22.dp)
                    .clickable { viewModel.refresh() },
            )
        }

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            PaneView(
                modifier = Modifier.weight(1f),
                title = state.left.directory.absolutePath,
                entries = state.left.entries,
                error = state.left.error,
                onUp = viewModel::upLeft,
                onOpenDirectory = viewModel::openLeft,
                onOpenFile = { actionTarget = it },
            )
            Box(Modifier.width(1.dp).fillMaxHeight().background(Outline))
            PaneView(
                modifier = Modifier.weight(1f),
                title = state.right.directory.absolutePath,
                entries = state.right.entries,
                error = state.right.error,
                onUp = viewModel::upRight,
                onOpenDirectory = viewModel::openRight,
                onOpenFile = { actionTarget = it },
            )
        }
    }

    actionTarget?.let { file ->
        FileActionsSheet(
            fileName = file.name,
            onDismiss = { actionTarget = null },
            onInject = {
                actionTarget = null
                onOpenInject(file.absolutePath)
            },
            onAntisplit = {
                actionTarget = null
                onOpenAntisplit(file.absolutePath)
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PaneView(
    modifier: Modifier,
    title: String,
    entries: List<File>,
    error: String?,
    onUp: () -> Unit,
    onOpenDirectory: (File) -> Unit,
    onOpenFile: (File) -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceVariant)
                .clickable(onClick = onUp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Folder, contentDescription = null, tint = Accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                title,
                color = TextSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontFamily = FontFamily.Monospace,
            )
        }

        if (error != null) {
            Text(
                error,
                color = TextSecondary,
                fontSize = 11.sp,
                modifier = Modifier.padding(12.dp),
            )
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(entries, key = { it.absolutePath }) { file ->
                val isApk = file.isFile && file.name.endsWith(".apk", ignoreCase = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = {
                                if (file.isDirectory) onOpenDirectory(file)
                                else if (isApk) onOpenFile(file)
                            },
                            onLongClick = {
                                if (isApk) onOpenFile(file)
                            },
                        )
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (file.isDirectory) Icons.Filled.Folder else Icons.Filled.Description,
                            contentDescription = null,
                            tint = if (isApk) Accent else TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            file.name,
                            color = if (isApk) Accent else TextPrimary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (file.isDirectory) "folder" else humanSize(file.length()),
                            color = TextSecondary,
                            fontSize = 9.sp,
                        )
                    }
                }
            }
        }
    }
}

private fun humanSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0)
}
