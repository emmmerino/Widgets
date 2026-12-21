package io.github.emmmerino.widgets

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Barlow = FontFamily(Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold))
val Figtree = FontFamily(Font(R.font.figtree))

/** The site's look (Brand: run-log's or På håret's colours, light and dark), Barlow Condensed headings, Figtree text. */
@Composable
fun RunLogTheme(content: @Composable () -> Unit) {
    val p = if (isSystemInDarkTheme()) Brand.dark else Brand.light
    val scheme = (if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()).copy(
        primary = Color(p.accent), onPrimary = if (isSystemInDarkTheme()) Color(0xFF1A0D06) else Color.White,
        background = Color(p.bg), onBackground = Color(p.ink),
        surface = Color(p.surface), onSurface = Color(p.ink),
        surfaceVariant = Color(p.sunk), onSurfaceVariant = Color(p.muted),
        outline = Color(p.line), error = Color(p.bad),
    )
    val body = TextStyle(fontFamily = Figtree)
    MaterialTheme(
        colorScheme = scheme,
        typography = MaterialTheme.typography.copy(
            bodyLarge = body.copy(fontSize = 16.sp), bodyMedium = body.copy(fontSize = 14.sp), bodySmall = body.copy(fontSize = 12.sp),
            labelLarge = body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            headlineMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 30.sp),
            titleMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
        ),
        content = content,
    )
}

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
