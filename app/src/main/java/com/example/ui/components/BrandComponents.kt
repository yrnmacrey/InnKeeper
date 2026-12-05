package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.LocalInnkeeperColors
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.WarmIvory

enum class StatusTone {
    SUCCESS, WARNING, ALERT, INFO, GOLD
}

/**
 * Custom typography-led lowercase wordmark "innkeeper" with signature geometric champagne-gold first "i".
 */
@Composable
fun InnkeeperWordmark(
    modifier: Modifier = Modifier,
    onDarkSurface: Boolean = false,
    fontSize: TextUnit = 22.sp,
    showSlogan: Boolean = false
) {
    val ext = LocalInnkeeperColors.current
    val restColor = if (onDarkSurface) WarmIvory else MaterialTheme.colorScheme.onBackground
    val goldColor = ext.champagneGold
    val markHeight = (fontSize.value * 0.95f).dp
    val markWidth = (fontSize.value * 0.56f).dp

    Column(modifier = modifier.semantics { contentDescription = "Innkeeper" }) {
        Row(verticalAlignment = Alignment.Bottom) {
            InnkeeperCustomI(
                width = markWidth,
                height = markHeight,
                color = goldColor,
                modifier = Modifier.padding(bottom = 2.dp)
            )
            Spacer(modifier = Modifier.width(1.dp))
            Text(
                text = "nnkeeper",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                letterSpacing = (-0.6).sp,
                color = restColor
            )
        }
        if (showSlogan) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Every detail. Under control.",
                style = MaterialTheme.typography.labelMedium,
                color = if (onDarkSurface) ChampagneGold else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun InnkeeperCustomI(
    width: Dp,
    height: Dp,
    color: Color = ChampagneGold,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(width = width, height = height)) {
        val w = size.width
        val h = size.height
        // Geometric chamfered dot
        val dotPath = Path().apply {
            moveTo(w * 0.25f, h * 0.04f)
            lineTo(w * 0.72f, h * 0.04f)
            lineTo(w * 0.85f, h * 0.14f)
            lineTo(w * 0.85f, h * 0.27f)
            lineTo(w * 0.25f, h * 0.27f)
            close()
        }
        drawPath(dotPath, color = color)

        // Authoritative stem with top-left serif & ledger plinth
        val stemPath = Path().apply {
            moveTo(w * 0.08f, h * 0.37f)
            lineTo(w * 0.78f, h * 0.37f)
            lineTo(w * 0.78f, h * 0.86f)
            lineTo(w * 0.96f, h * 0.86f)
            lineTo(w * 0.96f, h * 0.98f)
            lineTo(w * 0.08f, h * 0.98f)
            lineTo(w * 0.08f, h * 0.86f)
            lineTo(w * 0.32f, h * 0.86f)
            lineTo(w * 0.32f, h * 0.49f)
            lineTo(w * 0.08f, h * 0.49f)
            close()
        }
        drawPath(stemPath, color = color)
    }
}

@Composable
fun InnkeeperStatusBadge(
    label: String,
    tone: StatusTone,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalInnkeeperColors.current
    val (bg, fg) = when (tone) {
        StatusTone.SUCCESS -> ext.successContainer to ext.success
        StatusTone.WARNING -> ext.warningContainer to ext.warning
        StatusTone.ALERT -> ext.alertContainer to ext.alert
        StatusTone.INFO -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        StatusTone.GOLD -> Color(0xFF3C321E).copy(alpha = if (ext.isDark) 0.9f else 0.12f) to
            if (ext.isDark) ext.champagneGold else Color(0xFF705823)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun InnkeeperCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable () -> Unit
) {
    val ext = LocalInnkeeperColors.current
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) ext.champagneGold else ext.border
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        content()
    }
}

@Composable
fun InnkeeperMetricTile(
    label: String,
    value: String,
    subtitle: String? = null,
    icon: ImageVector,
    tone: StatusTone = StatusTone.INFO,
    modifier: Modifier = Modifier
) {
    val ext = LocalInnkeeperColors.current
    val accent = when (tone) {
        StatusTone.SUCCESS -> ext.success
        StatusTone.WARNING -> ext.warning
        StatusTone.ALERT -> ext.alert
        StatusTone.GOLD -> ext.champagneGold
        StatusTone.INFO -> MaterialTheme.colorScheme.primary
    }
    InnkeeperCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(accent.copy(alpha = 0.14f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun InnkeeperSectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun InnkeeperEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    action: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    InnkeeperCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(ForestGreen.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(16.dp))
                action()
            }
        }
    }
}

@Composable
fun GoldCornerRuleCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 2.dp.toPx()
        val len = 28.dp.toPx()
        drawLine(
            color = ChampagneGold.copy(alpha = 0.7f),
            start = Offset(size.width - len, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = stroke
        )
        drawLine(
            color = ChampagneGold.copy(alpha = 0.7f),
            start = Offset(size.width, 0f),
            end = Offset(size.width, len),
            strokeWidth = stroke
        )
    }
}
