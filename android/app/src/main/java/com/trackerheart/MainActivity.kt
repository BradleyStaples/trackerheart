package com.trackerheart

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.trackerheart.ui.theme.BrandBlue
import com.trackerheart.ui.theme.BrandBlueDark
import com.trackerheart.ui.theme.BrandGold
import com.trackerheart.ui.theme.BrandGoldLight
import com.trackerheart.ui.theme.BrandGray
import com.trackerheart.ui.theme.BrandPurple
import com.trackerheart.ui.theme.BrandTeal
import com.trackerheart.ui.theme.BrandTealLight
import com.trackerheart.ui.theme.TrackerHeartTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ThemePreviewScreen()
        }
    }
}

@Composable
fun ThemePreviewScreen() {
    TrackerHeartTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 48.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // ── Typography ──────────────────────────────────────────────

                Text(
                    "Trackerheart",
                    style = MaterialTheme.typography.headlineMedium,
                    color = BrandGold
                )
                Text(
                    "An app to track GM & Player resources",
                    style = MaterialTheme.typography.titleMedium,
                    color = BrandTeal
                )

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = BrandTeal.copy(alpha = 0.4f))
                Spacer(Modifier.height(8.dp))

                // Section heading (gold-light, small text)
                Text(
                    "TikTok Sans SemiBold — headings",
                    style = MaterialTheme.typography.titleSmall,
                    color = BrandGoldLight
                )
                Text(
                    "headlineLarge / headlineMedium / headlineSmall",
                    style = MaterialTheme.typography.headlineSmall,
                    color = BrandGray
                )
                Text(
                    "titleLarge  titleMedium  titleSmall",
                    style = MaterialTheme.typography.titleLarge,
                    color = BrandGray
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    "Geist Regular — body text",
                    style = MaterialTheme.typography.titleSmall,
                    color = BrandGoldLight
                )
                Text(
                    "bodyLarge: Fear starts at 0 and goes up to 12.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = BrandGray
                )
                Text(
                    "bodyMedium: Hope ranges from 0 to 6.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrandGray
                )
                Text(
                    "bodySmall: Armor Slots have a Max of 0–12.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrandGray
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    "Geist Bold — field labels",
                    style = MaterialTheme.typography.titleSmall,
                    color = BrandGoldLight
                )
                Text(
                    "labelLarge: Game Name",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandGray
                )
                Text(
                    "labelMedium: Player Name",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrandGray
                )

                Spacer(Modifier.height(8.dp))

                // Teal-light links
                Text(
                    "License & Credits  ·  teal-light link text",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrandTealLight
                )
                // Character/Game name (gold-light small)
                Text(
                    "Character Name  ·  gold-light small text",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrandGoldLight
                )

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = BrandTeal.copy(alpha = 0.4f))
                Spacer(Modifier.height(8.dp))

                // ── Color palette ───────────────────────────────────────────

                Text(
                    "Brand colors",
                    style = MaterialTheme.typography.titleSmall,
                    color = BrandGoldLight
                )
                ColorSwatch("purple  #6946a6  — screen background", BrandPurple)
                ColorSwatch("gray    #f3f5f8  — body text", BrandGray)
                ColorSwatch("gold    #e7c74b  — app title (large text)", BrandGold)
                ColorSwatch("gold-light  #ffdf20  — section headings", BrandGoldLight)
                ColorSwatch("teal    #83cdc2  — subtitles, dividers (large text)", BrandTeal)
                ColorSwatch("teal-light  #96f7e4  — links", BrandTealLight)
                ColorSwatch("blue    #467ff7  — filled resource icons", BrandBlue)
                ColorSwatch("blue-dark   #1447e6  — input field text", BrandBlueDark)
            }
        }
    }
}

@Composable
private fun ColorSwatch(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .background(color)
                .border(1.dp, BrandGray.copy(alpha = 0.5f))
        )
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = BrandGray
        )
    }
}

@Preview(name = "Theme preview", showSystemUi = true)
@Composable
fun ThemePreviewScreenPreview() {
    ThemePreviewScreen()
}
