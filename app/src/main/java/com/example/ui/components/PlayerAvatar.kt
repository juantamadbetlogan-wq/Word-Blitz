package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.util.AvatarCatalog

@Composable
fun PlayerAvatar(
    avatarId: String?,
    contentDescription: String,
    size: Dp = 44.dp,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
    borderWidth: Dp = 1.5.dp,
    modifier: Modifier = Modifier
) {
    val safeId = AvatarCatalog.sanitizeAvatarId(avatarId)
    val customBitmap = remember(safeId) {
        if (safeId.startsWith("b64:")) AvatarCatalog.decodeCustomAvatarBitmap(safeId) else null
    }
    val preset = remember(safeId) {
        AvatarCatalog.presetForId(safeId) ?: AvatarCatalog.presets.first()
    }

    Surface(
        shape = CircleShape,
        border = if (borderWidth > 0.dp) BorderStroke(borderWidth, borderColor) else null,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.size(size)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (customBitmap != null) {
                Image(
                    bitmap = customBitmap.asImageBitmap(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = preset.drawableRes),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
