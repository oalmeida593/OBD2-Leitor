package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.obd.ConnectionState
import com.example.obd.DtcCategory
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.Obd2Theme

@Composable
fun ConnectionStatusPill(
    state: ConnectionState,
    modifier: Modifier = Modifier,
) {
    val diag = Obd2Theme.diagnostic
    val (label, dotColor, containerColor, textColor) = when (state) {
        ConnectionState.Disconnected -> StatusStyle(
            label = "Desconectado",
            dot = MaterialTheme.colorScheme.onSurfaceVariant,
            container = MaterialTheme.colorScheme.surfaceContainerHigh,
            text = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        is ConnectionState.Connecting -> StatusStyle(
            label = "Conectando…",
            dot = MaterialTheme.colorScheme.primary,
            container = MaterialTheme.colorScheme.primaryContainer,
            text = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        is ConnectionState.Initializing -> StatusStyle(
            label = "Init AT…",
            dot = MaterialTheme.colorScheme.primary,
            container = MaterialTheme.colorScheme.primaryContainer,
            text = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        is ConnectionState.Connected -> StatusStyle(
            label = "Conectado",
            dot = diag.success,
            container = diag.successContainer,
            text = diag.onSuccessContainer,
        )
        is ConnectionState.Error -> StatusStyle(
            label = "Erro",
            dot = MaterialTheme.colorScheme.error,
            container = MaterialTheme.colorScheme.errorContainer,
            text = MaterialTheme.colorScheme.onErrorContainer,
        )
    }

    val animatedBg by animateColorAsState(containerColor, label = "status_bg")

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = animatedBg,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

private data class StatusStyle(
    val label: String,
    val dot: Color,
    val container: Color,
    val text: Color,
)

@Composable
fun DtcCodeBadge(
    code: String,
    category: DtcCategory,
    modifier: Modifier = Modifier,
) {
    val diag = Obd2Theme.diagnostic
    val (bg, fg) = when (category) {
        DtcCategory.POWERTRAIN -> diag.warningContainer to diag.warning
        DtcCategory.CHASSIS -> diag.catChassisBg to diag.catChassis
        DtcCategory.BODY -> diag.catBodyBg to diag.catBody
        DtcCategory.NETWORK -> diag.catNetworkBg to diag.catNetwork
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = code,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
fun NoticeBanner(
    title: String? = null,
    body: String,
    isWarning: Boolean = false,
    icon: ImageVector = if (isWarning) Icons.Outlined.WarningAmber else Icons.Outlined.Info,
    modifier: Modifier = Modifier,
) {
    val diag = Obd2Theme.diagnostic
    val accent = if (isWarning) diag.warning else MaterialTheme.colorScheme.onSurfaceVariant
    val bg = if (isWarning) diag.warningContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow
    val borderColor = if (isWarning) diag.warning.copy(alpha = 0.35f) else diag.border

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = bg,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isWarning) diag.onWarningContainer else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isWarning) diag.onWarningContainer.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    body: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    action: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, Obd2Theme.diagnostic.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, accentColor.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (action != null) {
                Spacer(modifier = Modifier.padding(top = 4.dp))
                action()
            }
        }
    }
}

fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(java.util.Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
