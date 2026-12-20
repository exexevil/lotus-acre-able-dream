package com.example.ui.components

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.Velour

/**
 * Transparent, user-controlled first-launch All Files Access explanation overlay.
 * Appears only when real Android permission is not granted and user has not yet
 * completed the introductory flow. Never loops back to Settings automatically.
 */
@Composable
fun AllFilesAccessOverlay(
    isSpecialAccessApi: Boolean,
    returnedWithoutGrant: Boolean,
    onGrantClick: () -> Unit,
    onContinueLimited: () -> Unit,
) {
    val t = Velour.tokens
    val cardShape = RoundedCornerShape(28.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        t.bg.copy(alpha = 0.94f),
                        t.bg.copy(alpha = 0.98f),
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .testTag("all_files_onboarding_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .clip(cardShape)
                .background(t.surface.copy(alpha = 0.90f))
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            t.fg.copy(alpha = 0.16f),
                            t.line.copy(alpha = 0.35f),
                        )
                    ),
                    shape = cardShape,
                )
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(t.accent.copy(alpha = 0.16f))
                    .border(1.dp, t.accent.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = t.accent,
                    modifier = Modifier.size(30.dp),
                )
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "WHISPER",
                style = MaterialTheme.typography.labelSmall,
                color = t.accent,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.all_files_title),
                style = MaterialTheme.typography.headlineMedium.copy(fontStyle = FontStyle.Italic),
                color = t.fg,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (isSpecialAccessApi) {
                    stringResource(R.string.all_files_body)
                } else {
                    stringResource(R.string.all_files_legacy_body)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = t.muted,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(20.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(t.bg.copy(alpha = 0.55f))
                    .border(1.dp, t.line.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AccessFeatureRow(
                    icon = Icons.Rounded.FolderOpen,
                    text = "Browse, organize, and sync local music folders",
                )
                AccessFeatureRow(
                    icon = Icons.Rounded.Image,
                    text = "Read embedded album artwork & thumbnails",
                )
                AccessFeatureRow(
                    icon = Icons.Rounded.Lyrics,
                    text = "Auto-detect local .lrc synced lyrics",
                )
                AccessFeatureRow(
                    icon = Icons.Rounded.Security,
                    text = "100% private — nothing is uploaded",
                )
            }

            if (returnedWithoutGrant) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.all_files_not_granted_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = t.accent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(t.accent.copy(alpha = 0.10f))
                        .border(1.dp, t.accent.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }

            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onGrantClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = t.accent,
                    contentColor = t.accentInk,
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("grant_file_access_button"),
            ) {
                Text(
                    text = if (returnedWithoutGrant) {
                        stringResource(R.string.retry_access)
                    } else {
                        stringResource(R.string.grant_file_access)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = t.accentInk,
                )
            }
            Spacer(Modifier.height(6.dp))
            TextButton(
                onClick = onContinueLimited,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("continue_limited_access_button"),
            ) {
                Text(
                    text = stringResource(R.string.continue_limited),
                    style = MaterialTheme.typography.bodyMedium,
                    color = t.muted,
                )
            }
            if (isSpecialAccessApi) {
                Text(
                    text = "Opens Android Settings · All files access",
                    style = MaterialTheme.typography.labelMedium,
                    color = t.faint.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun AccessFeatureRow(
    icon: ImageVector,
    text: String,
) {
    val t = Velour.tokens
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = t.accent.copy(alpha = 0.9f),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = t.fg.copy(alpha = 0.92f),
        )
    }
}
