package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.*

enum class PillTone { NEUTRAL, CYAN, GREEN, GOLD, RED }

@Composable
fun GaigsCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = if (highlighted) GaigsPanel2 else GaigsPanel,
        border = BorderStroke(1.dp, if (highlighted) GaigsCyan.copy(alpha = 0.35f) else GaigsLine)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
fun GaigsTagPill(
    text: String,
    tone: PillTone = PillTone.NEUTRAL,
    modifier: Modifier = Modifier
) {
    val (bg, fg, border) = when (tone) {
        PillTone.GREEN -> Triple(GaigsGreenContainer, GaigsGreen, GaigsGreen.copy(alpha = 0.3f))
        PillTone.GOLD -> Triple(GaigsGoldContainer, GaigsGold, GaigsGold.copy(alpha = 0.3f))
        PillTone.RED -> Triple(GaigsRedContainer, GaigsRed, GaigsRed.copy(alpha = 0.3f))
        PillTone.CYAN -> Triple(GaigsCyanContainer, GaigsCyanSoft, GaigsCyan.copy(alpha = 0.35f))
        PillTone.NEUTRAL -> Triple(GaigsPanel3, GaigsMuted, GaigsLine)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CapabilityStrip(
    badge: String,
    tone: PillTone,
    headline: String,
    detail: String
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = GaigsPanel2,
        border = BorderStroke(1.dp, GaigsLine),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GaigsTagPill(text = badge, tone = tone)
            Column(modifier = Modifier.weight(1f)) {
                Text(headline, style = MaterialTheme.typography.titleSmall, color = GaigsText)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
            }
        }
    }
}

@Composable
fun PageHeader(
    title: String,
    subtitle: String,
    primaryActionLabel: String? = null,
    primaryActionTag: String = "page_primary_action",
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = GaigsText)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = GaigsMuted)
        if (primaryActionLabel != null || secondaryActionLabel != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        border = BorderStroke(1.dp, GaigsLine),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(secondaryActionLabel, color = GaigsText)
                    }
                }
                if (primaryActionLabel != null && onPrimaryAction != null) {
                    Button(
                        onClick = onPrimaryAction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GaigsCyan,
                            contentColor = GaigsBg
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(primaryActionTag)
                    ) {
                        Text(primaryActionLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun MetricChipBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(GaigsPanel2)
            .border(1.dp, GaigsLine, MaterialTheme.shapes.small)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = GaigsMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleMedium, color = GaigsText, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    GaigsCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(GaigsCyanContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = GaigsCyan)
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = GaigsText)
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = GaigsMuted
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(actionLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun QuickTileButton(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color = GaigsCyan,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 92.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = GaigsPanel2,
        border = BorderStroke(1.dp, GaigsLine)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(title, style = MaterialTheme.typography.titleSmall, color = GaigsText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = GaigsMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun ProofBannerBox(title: String, detail: String, tone: PillTone = PillTone.NEUTRAL) {
    val bg = when (tone) {
        PillTone.GOLD -> GaigsGoldContainer.copy(alpha = 0.65f)
        PillTone.GREEN -> GaigsGreenContainer.copy(alpha = 0.65f)
        PillTone.RED -> GaigsRedContainer.copy(alpha = 0.65f)
        else -> GaigsPanel3
    }
    val titleColor = when (tone) {
        PillTone.GOLD -> GaigsGold
        PillTone.GREEN -> GaigsGreen
        PillTone.RED -> GaigsRed
        else -> GaigsCyanSoft
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(bg)
            .border(1.dp, titleColor.copy(alpha = 0.25f), MaterialTheme.shapes.small)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = titleColor)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
    }
}

fun gaigsHeroBrush(): Brush = Brush.linearGradient(
    colors = listOf(Color(0xFF0E233A), Color(0xFF0C1826), Color(0xFF0A2133))
)
