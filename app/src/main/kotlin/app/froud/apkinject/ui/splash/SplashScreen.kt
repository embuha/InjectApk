package app.froud.apkinject.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.froud.apkinject.R
import app.froud.apkinject.ui.theme.Accent
import app.froud.apkinject.ui.theme.Bg
import app.froud.apkinject.ui.theme.TextPrimary
import app.froud.apkinject.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val appear = remember { Animatable(0f) }
    val pulse = rememberInfiniteTransition(label = "splash-pulse")
    val float by pulse.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "splash-float",
    )

    LaunchedEffect(Unit) {
        appear.animateTo(1f, animationSpec = tween(600))
        delay(1400)
        onFinished()
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Bg),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(
                painter = painterResource(R.drawable.ic_logo),
                contentDescription = null,
                modifier = Modifier
                    .size(132.dp)
                    .graphicsLayer {
                        translationY = float
                        scaleX = 0.85f + appear.value * 0.15f
                        scaleY = 0.85f + appear.value * 0.15f
                    }
                    .alpha(appear.value),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = "InjectApk",
                color = TextPrimary,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.alpha(appear.value).scale(1f),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Analyze • Optimize • Inject",
                color = Accent,
                fontSize = 12.sp,
                letterSpacing = 1.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(appear.value * 0.9f),
            )
            Spacer(Modifier.height(28.dp))
            Text(
                text = "menyiapkan mesin analisis",
                color = TextSecondary,
                fontSize = 11.sp,
                modifier = Modifier.alpha(appear.value * 0.6f),
            )
        }
    }
}
