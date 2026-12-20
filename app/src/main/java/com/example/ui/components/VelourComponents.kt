package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Track
import com.example.data.formatClock
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.Velour
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object ArtworkCache {
    private val cache = object : LruCache<String, ImageBitmap>(40) {}

    fun get(path: String?): ImageBitmap? = if (path != null) cache.get(path) else null

    fun put(path: String, bmp: ImageBitmap) {
        cache.put(path, bmp)
    }

    fun evict(path: String?) {
        if (path != null) cache.remove(path)
    }

    fun clear() {
        cache.evictAll()
    }
}

@Composable
fun ArtImage(
    path: String?,
    title: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(Velour.tokens.artRadius),
    revision: Int = 0,
) {
    val t = Velour.tokens
    var bitmap by remember(path, revision) { mutableStateOf(ArtworkCache.get(path)) }

    LaunchedEffect(path, revision) {
        if (path.isNullOrBlank()) {
            bitmap = null
            return@LaunchedEffect
        }
        val cached = ArtworkCache.get(path)
        if (cached != null) {
            bitmap = cached
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            val file = File(path)
            if (!file.exists()) null
            else runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
        if (loaded != null) {
            ArtworkCache.put(path, loaded)
        }
        bitmap = loaded
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(t.surface2),
        contentAlignment = Alignment.Center,
    ) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current,
                contentDescription = "$title artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val initial = title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
            Text(
                text = initial,
                fontFamily = FrauncesFontFamily,
                fontSize = 22.sp,
                color = t.accent,
            )
        }
    }
}

@Composable
fun VelourIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    content: @Composable () -> Unit,
) {
    val t = Velour.tokens
    IconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            val tint = if (active) t.accent else t.fg
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides tint,
                content = content,
            )
        }
    }
}

@Composable
fun LibraryHeader(
    title: String,
    showBack: Boolean,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onSort: () -> Unit,
    onSettings: () -> Unit,
) {
    val t = Velour.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = t.pagePaddingX)
            .padding(top = 18.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (showBack) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onBack)
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                        .testTag("header_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = t.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Back",
                        style = MaterialTheme.typography.bodyMedium,
                        color = t.accent,
                    )
                }
            } else {
                Text(
                    text = "VELOUR",
                    style = MaterialTheme.typography.labelSmall,
                    color = t.muted,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = t.fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            VelourIconButton(
                contentDescription = stringResource(R.string.cd_add_music),
                onClick = onAdd,
                modifier = Modifier.testTag("header_add_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(22.dp))
            }
            VelourIconButton(
                contentDescription = stringResource(R.string.cd_sort),
                onClick = onSort,
                modifier = Modifier.testTag("header_sort_button"),
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            VelourIconButton(
                contentDescription = stringResource(R.string.cd_settings),
                onClick = onSettings,
                modifier = Modifier.testTag("header_settings_button"),
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun SectionTitle(
    title: String,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val t = Velour.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = t.fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (action != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = action,
                    style = MaterialTheme.typography.bodyMedium,
                    color = t.accent,
                )
            }
        }
    }
}

@Composable
fun EmptyLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = Velour.tokens.muted,
    )
}

@Composable
fun FavIcon(on: Boolean) {
    Icon(
        imageVector = if (on) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        contentDescription = null,
        tint = if (on) Velour.tokens.accent else Velour.tokens.fg,
        modifier = Modifier.size(22.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    selecting: Boolean,
    selected: Boolean,
    artRevision: Int,
    subtitle: String? = null,
    showMove: Boolean = false,
    onPlay: () -> Unit,
    onLongPress: () -> Unit,
    onMenu: () -> Unit,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    val t = Velour.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = t.rowMinHeight)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) t.surface2 else androidx.compose.ui.graphics.Color.Transparent)
            .combinedClickable(
                onClick = { if (selecting) onLongPress() else onPlay() },
                onLongClick = onLongPress,
            )
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag("track_row_${track.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtImage(
            path = track.artPath,
            title = track.title,
            revision = artRevision,
            modifier = Modifier.size(t.thumbSize),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isCurrent) t.accent else t.fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle ?: track.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = t.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isCurrent && isPlaying) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Pause,
                contentDescription = "Playing",
                tint = t.accent,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatClock(track.duration),
            style = MaterialTheme.typography.bodyMedium,
            color = t.faint,
        )
        if (showMove) {
            VelourIconButton(
                contentDescription = stringResource(R.string.cd_move_up),
                onClick = { onMoveUp?.invoke() },
            ) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            VelourIconButton(
                contentDescription = stringResource(R.string.cd_move_down),
                onClick = { onMoveDown?.invoke() },
            ) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        VelourIconButton(
            contentDescription = "Actions for ${track.title}",
            onClick = onMenu,
        ) {
            Icon(Icons.Rounded.MoreHoriz, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        if (selecting) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) t.accent else androidx.compose.ui.graphics.Color.Transparent)
                    .border(1.dp, if (selected) t.accent else t.line, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = t.accentInk,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongCard(
    track: Track,
    selecting: Boolean,
    selected: Boolean,
    artRevision: Int,
    onPlay: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = Velour.tokens
    val shape = RoundedCornerShape(t.cardRadius)
    Column(
        modifier = modifier
            .clip(shape)
            .background(t.panelColor)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) t.accent else t.panelBorder,
                shape = shape,
            )
            .combinedClickable(
                onClick = { if (selecting) onLongPress() else onPlay() },
                onLongClick = onLongPress,
            ),
    ) {
        ArtImage(
            path = track.artPath,
            title = track.title,
            revision = artRevision,
            shape = RoundedCornerShape(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.labelLarge,
                color = t.fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.labelMedium,
                color = t.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun CollectionCard(
    title: String,
    subtitle: String,
    artPath: String?,
    artRevision: Int,
    onClick: () -> Unit,
) {
    val t = Velour.tokens
    Column(
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(t.artRadius))
            .clickable(onClick = onClick),
    ) {
        ArtImage(
            path = artPath,
            title = title,
            revision = artRevision,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = t.fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelMedium,
            color = t.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SelectBar(
    count: Int,
    onPlay: () -> Unit,
    onPlaylist: () -> Unit,
    onFavoriteAll: () -> Unit,
    onCancel: () -> Unit,
) {
    val t = Velour.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = t.pagePaddingX, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(t.panelColor)
            .border(1.dp, t.panelBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("$count selected", style = MaterialTheme.typography.bodyMedium, color = t.fg)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onPlay) { Text("Play", color = t.accent) }
            TextButton(onClick = onPlaylist) { Text("Playlist", color = t.fg) }
            VelourIconButton(contentDescription = "Toggle favorites", onClick = onFavoriteAll) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            TextButton(onClick = onCancel) { Text("Cancel", color = t.muted) }
        }
    }
}

@Composable
fun VelourToast(message: String, modifier: Modifier = Modifier) {
    val t = Velour.tokens
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(t.fg)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = t.bg,
        )
    }
}
