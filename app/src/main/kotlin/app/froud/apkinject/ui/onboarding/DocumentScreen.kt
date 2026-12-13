package app.froud.apkinject.ui.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.froud.apkinject.ui.components.PrimaryButton
import app.froud.apkinject.ui.theme.Bg
import app.froud.apkinject.ui.theme.TextPrimary
import app.froud.apkinject.ui.theme.TextSecondary
import androidx.compose.foundation.background

/** Onboarding document: app function and security model, loaded from assets. */
@Composable
fun DocumentScreen(onContinue: () -> Unit) {
    val context = LocalContext.current
    val sections = remember {
        listOf(
            "Fungsi Aplikasi" to readAsset(context, "docs/fungsi.md"),
            "Keamanan" to readAsset(context, "docs/keamanan.md"),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(20.dp),
    ) {
        Text("Dokumen", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        sections.forEach { (title, body) ->
            Text(title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(body.trim(), color = TextSecondary, fontSize = 13.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(18.dp))
        }

        PrimaryButton(text = "Masuk ke Home", onClick = onContinue)
        Spacer(Modifier.height(20.dp))
    }
}

private fun readAsset(context: android.content.Context, name: String): String =
    runCatching { context.assets.open(name).bufferedReader().use { it.readText() } }
        .getOrDefault("(dokumen tidak tersedia)")
