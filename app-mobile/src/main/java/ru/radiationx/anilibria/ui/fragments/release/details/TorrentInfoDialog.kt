package ru.radiationx.anilibria.ui.fragments.release.details

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors

/**
 * Информация о торрент-раздачах (Compose-диалог, показывается из ReleaseRoute).
 */
@Composable
fun TorrentInfoDialog(
    onSearch: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(8.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.divider),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "Вы можете скачивать серии через Torrent клиент и смотреть их оффлайн через сторонний плеер.",
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "HEVC - более эффективный видео формат. При сравнимом качестве изображения, вес файла может быть меньше в несколько раз.",
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Зеленая галочка - означает, что этот формат предпочтителен для вашего устройства. Зависит от аппаратных возможностей декодирования HEVC видео.",
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onSearch,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text(text = "Скачать торрент клиент".uppercase(), fontSize = 14.sp)
                }
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text(text = "Отмена".uppercase(), fontSize = 14.sp)
                }
            }
        }
    }
}
