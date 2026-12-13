package app.froud.apkinject.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.froud.apkinject.ui.theme.Outline
import app.froud.apkinject.ui.theme.Surface

@Composable
fun CardSurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    var root = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(Surface)
        .border(1.dp, Outline, shape)
    if (onClick != null) root = root.clickable(onClick = onClick)
    Column(modifier = root.padding(18.dp), content = content)
}

@Composable
fun DividerLine(modifier: Modifier = Modifier, color: Color = Outline) {
    androidx.compose.foundation.layout.Box(
        modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .background(color),
    )
}
