package com.lokamusic.player.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lokamusic.player.model.AudioQualityTier
import com.lokamusic.player.model.TrackDetailedMetadata

@Composable
fun AudioQualityBadgeRow(
    metadata: TrackDetailedMetadata,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tierColor = when (metadata.qualityTier) {
        AudioQualityTier.HI_RES_LOSSLESS -> Color(0xFFF5B731)
        AudioQualityTier.LOSSLESS -> MaterialTheme.colorScheme.primary
        AudioQualityTier.HIGH_QUALITY -> MaterialTheme.colorScheme.secondary
        AudioQualityTier.STANDARD -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val tierIcon = when (metadata.qualityTier) {
        AudioQualityTier.HI_RES_LOSSLESS -> Icons.Rounded.Verified
        AudioQualityTier.LOSSLESS -> Icons.Rounded.HighQuality
        else -> Icons.Rounded.GraphicEq
    }

    Row(
        modifier = modifier.let { base ->
            if (onClick != null) base.clickable(onClick = onClick) else base
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = tierColor.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, tierColor.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = tierIcon,
                    contentDescription = null,
                    tint = tierColor,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = metadata.qualityTier.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = tierColor,
                    maxLines = 1
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
        ) {
            Text(
                text = metadata.compactSpecBadge(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
