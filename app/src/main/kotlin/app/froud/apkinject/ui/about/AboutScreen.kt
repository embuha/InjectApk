package app.froud.apkinject.ui.about

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.froud.apkinject.BuildConfig
import app.froud.apkinject.ui.components.CardSurface
import app.froud.apkinject.ui.theme.Accent
import app.froud.apkinject.ui.theme.Bg
import app.froud.apkinject.ui.theme.TextPrimary
import app.froud.apkinject.ui.theme.TextSecondary

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val fungsi = runCatching {
        context.assets.open("docs/fungsi.md").bufferedReader().use { it.readText() }
    }.getOrDefault("")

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
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(24.dp).clickable(onClick = onBack),
            )
            Spacer(Modifier.width(12.dp))
            Text("About", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(16.dp))

        CardSurface {
            Row {
                Text("Inject", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Apk", color = Accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Text("Versi ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Text("Analyze • Optimize • Inject", color = Accent, fontSize = 12.sp)
        }

        Spacer(Modifier.height(14.dp))

        CardSurface {
            Text("Fungsi", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
            Text(fungsi.trim(), color = TextSecondary, fontSize = 12.sp, lineHeight = 19.sp)
        }

        Spacer(Modifier.height(14.dp))

        CardSurface {
            Text("Teknis", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
            listOf(
                "minSdk 28 · targetSdk 35",
                "Engine native C++ (NDK) untuk ZIP, DEX, ELF, AXML",
                "Rebuild + tanda tangan v1/v2 di perangkat",
                "Laporan: /storage/emulated/0/InjectApk-Results/log.<paket>.md",
            ).forEach {
                Text("• $it", color = TextSecondary, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
