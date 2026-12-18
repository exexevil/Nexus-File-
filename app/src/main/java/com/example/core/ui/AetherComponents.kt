package com.example.core.ui

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.ImageLoader
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import coil.request.videoFramePercent
import coil.size.Precision
import com.example.core.designsystem.LocalAetherTokens
import com.example.domain.AudioTrack
import com.example.domain.CategorySummary
import com.example.domain.FileCategorizer
import com.example.domain.FileCategory
import com.example.domain.FileDoubleTapBehavior
import com.example.domain.FileItem
import com.example.domain.FormatUtils
import com.example.domain.StorageVolumeInfo
import com.example.domain.SwipeFileAction
import com.example.domain.SwipeSensitivity
import com.example.domain.ThumbnailQuality
import java.io.File
import kotlin.math.roundToInt

val LocalAetherImageLoader = compositionLocalOf<ImageLoader?> { null }

internal fun normalizeThumbnailUri(uriString: String): Uri {
  return if (uriString.startsWith("/")) {
    Uri.fromFile(File(uriString))
  } else {
    Uri.parse(uriString)
  }
}

@Composable
fun AetherGlassCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  cornerRadius: Dp? = null,
  content: @Composable () -> Unit,
) {
  val tokens = LocalAetherTokens.current
  val shape = RoundedCornerShape(cornerRadius ?: tokens.cardCornerRadius)
  val border = BorderStroke(1.dp, tokens.borderSubtle)
  val bg = tokens.surfaceGlass

  if (onClick != null) {
    Surface(
      onClick = onClick,
      modifier = modifier,
      shape = shape,
      color = bg,
      border = border,
      tonalElevation = tokens.cardElevation,
      content = content,
    )
  } else {
    Surface(
      modifier = modifier,
      shape = shape,
      color = bg,
      border = border,
      tonalElevation = tokens.cardElevation,
      content = content,
    )
  }
}

@Composable
fun AetherSearchBar(
  query: String,
  isSearchActive: Boolean,
  onQueryChange: (String) -> Unit,
  onSearchSubmit: () -> Unit,
  onActiveChange: (Boolean) -> Unit,
  onOpenDrawer: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAetherTokens.current
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .height(54.dp)
      .testTag("search_bar"),
    shape = RoundedCornerShape(tokens.pillCornerRadius),
    color = tokens.surfaceElevated.copy(alpha = if (tokens.performanceMode) 0.96f else 0.88f),
    border = BorderStroke(1.dp, tokens.borderSubtle),
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (isSearchActive) {
        IconButton(
          onClick = { onActiveChange(false) },
          modifier = Modifier.testTag("search_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Close search",
            tint = tokens.textPrimary,
          )
        }
      } else {
        IconButton(
          onClick = onOpenDrawer,
          modifier = Modifier.testTag("drawer_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Menu,
            contentDescription = "Open navigation menu",
            tint = tokens.textPrimary,
          )
        }
      }

      Box(
        modifier = Modifier
          .weight(1f)
          .clickable(enabled = !isSearchActive) { onActiveChange(true) }
          .padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        if (isSearchActive) {
          BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = tokens.textPrimary),
            cursorBrush = SolidColor(tokens.primaryAccent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("search_input"),
            decorationBox = { innerTextField ->
              if (query.isEmpty()) {
                Text(
                  text = "Search files, folders, media…",
                  style = MaterialTheme.typography.bodyLarge,
                  color = tokens.textSecondary,
                )
              }
              innerTextField()
            },
          )
        } else {
          Text(
            text = "Search Aether Files",
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (isSearchActive && query.isNotEmpty()) {
        IconButton(
          onClick = { onQueryChange("") },
          modifier = Modifier.testTag("search_clear_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Clear search",
            tint = tokens.textSecondary,
          )
        }
      } else {
        IconButton(
          onClick = {
            if (!isSearchActive) onActiveChange(true) else onSearchSubmit()
          },
          modifier = Modifier.testTag("search_icon_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Search,
            contentDescription = "Search",
            tint = tokens.primaryAccent,
          )
        }
      }
    }
  }
}

@Composable
fun CategoryIconBadge(
  category: FileCategory,
  size: Dp = 42.dp,
  modifier: Modifier = Modifier,
) {
  val (icon, tint) = when (category) {
    FileCategory.DOWNLOADS -> Icons.Default.Download to Color(0xFF47D1FF)
    FileCategory.IMAGES -> Icons.Default.Image to Color(0xFF60A5FA)
    FileCategory.VIDEOS -> Icons.Default.VideoFile to Color(0xFFA78BFA)
    FileCategory.AUDIO -> Icons.Default.AudioFile to Color(0xFF34D399)
    FileCategory.DOCUMENTS -> Icons.Default.Description to Color(0xFFFBBF24)
    FileCategory.APPS -> Icons.Default.Apps to Color(0xFFF472B6)
    FileCategory.FOLDERS -> Icons.Default.Folder to Color(0xFF5B8CFF)
    FileCategory.OTHER -> Icons.AutoMirrored.Filled.InsertDriveFile to Color(0xFF94A3B8)
  }
  Box(
    modifier = modifier
      .size(size)
      .clip(RoundedCornerShape(12.dp))
      .background(tint.copy(alpha = 0.16f)),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = category.label,
      tint = tint,
      modifier = Modifier.size(size * 0.56f),
    )
  }
}

@Composable
fun FileThumbnail(
  item: FileItem,
  thumbnailsEnabled: Boolean,
  size: Dp = 48.dp,
  cornerRadius: Dp = 12.dp,
  imageThumbnailsEnabled: Boolean = true,
  videoThumbnailsEnabled: Boolean = true,
  thumbnailQuality: ThumbnailQuality = ThumbnailQuality.BALANCED,
  fillContainer: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAetherTokens.current
  val isImageCandidate = remember(item.isDirectory, item.category, item.mimeType, item.extension, item.name) {
    FileCategorizer.isImageThumbnailCandidate(item)
  }
  val isVideoCandidate = remember(item.isDirectory, item.category, item.mimeType, item.extension, item.name) {
    FileCategorizer.isVideoThumbnailCandidate(item)
  }
  val shouldLoadThumb = thumbnailsEnabled && !item.isDirectory &&
    ((isImageCandidate && imageThumbnailsEnabled) || (isVideoCandidate && videoThumbnailsEnabled))

  val maxPx = if (tokens.performanceMode) {
    minOf(thumbnailQuality.maxPx, 256)
  } else {
    thumbnailQuality.maxPx
  }

  val containerModifier = if (fillContainer) {
    modifier.fillMaxSize()
  } else {
    modifier.size(size)
  }

  if (!shouldLoadThumb) {
    Box(
      modifier = containerModifier
        .clip(RoundedCornerShape(cornerRadius))
        .testTag("file_thumbnail_fallback_${item.name}"),
      contentAlignment = Alignment.Center,
    ) {
      CategoryIconBadge(
        category = item.category,
        size = if (fillContainer) 48.dp else size,
      )
    }
    return
  }

  val context = LocalContext.current
  val imageLoader = LocalAetherImageLoader.current ?: remember(context) { Coil.imageLoader(context) }
  val parsedUri = remember(item.uriString) { normalizeThumbnailUri(item.uriString) }
  val cacheKey = "${item.uriString}|${item.dateModifiedMillis}|${item.sizeBytes}|$maxPx|${if (isVideoCandidate) "v" else "i"}"

  val request = remember(cacheKey, parsedUri) {
    ImageRequest.Builder(context)
      .data(parsedUri)
      .size(maxPx)
      .precision(Precision.INEXACT)
      .memoryCacheKey(cacheKey)
      .diskCacheKey(cacheKey)
      .crossfade(false)
      .apply {
        if (isVideoCandidate) {
          decoderFactory(VideoFrameDecoder.Factory())
          videoFramePercent(0.15)
        }
      }
      .build()
  }

  val painter = rememberAsyncImagePainter(
    model = request,
    imageLoader = imageLoader,
  )

  Box(
    modifier = containerModifier
      .clip(RoundedCornerShape(cornerRadius))
      .background(tokens.surfaceElevated)
      .testTag("file_thumbnail_${item.name}"),
    contentAlignment = Alignment.Center,
  ) {
    when (painter.state) {
      is AsyncImagePainter.State.Success -> {
        Image(
          painter = painter,
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      is AsyncImagePainter.State.Loading -> {
        CategoryIconBadge(
          category = item.category,
          size = if (fillContainer) 44.dp else size * 0.88f,
        )
      }
      is AsyncImagePainter.State.Error,
      is AsyncImagePainter.State.Empty -> {
        CategoryIconBadge(
          category = item.category,
          size = if (fillContainer) 48.dp else size,
        )
      }
    }

    if (isVideoCandidate) {
      Box(
        modifier = Modifier
          .size(if (fillContainer) 28.dp else 20.dp)
          .clip(CircleShape)
          .background(Color.Black.copy(alpha = 0.58f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Default.PlayArrow,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(if (fillContainer) 18.dp else 14.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileListRow(
  item: FileItem,
  thumbnailsEnabled: Boolean,
  isSelected: Boolean,
  selectionMode: Boolean,
  isStarred: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onOpen: () -> Unit,
  onShare: () -> Unit,
  onRename: () -> Unit,
  onMoveOrCopy: () -> Unit,
  onStarToggle: () -> Unit,
  onMoveToSafeFolder: () -> Unit,
  onTrashOrDelete: () -> Unit,
  onInfo: () -> Unit,
  modifier: Modifier = Modifier,
  imageThumbnailsEnabled: Boolean = true,
  videoThumbnailsEnabled: Boolean = true,
  thumbnailQuality: ThumbnailQuality = ThumbnailQuality.BALANCED,
  longPressSelectionEnabled: Boolean = true,
  doubleTapBehavior: FileDoubleTapBehavior = FileDoubleTapBehavior.DISABLED,
  onDoubleTap: (() -> Unit)? = null,
  swipeGesturesEnabled: Boolean = false,
  leftSwipeAction: SwipeFileAction = SwipeFileAction.INFO,
  rightSwipeAction: SwipeFileAction = SwipeFileAction.STAR,
  swipeSensitivity: SwipeSensitivity = SwipeSensitivity.BALANCED,
  swipeActivationDistanceDp: Int = 56,
  gestureHapticFeedbackEnabled: Boolean = true,
  activeSwipedUri: String? = null,
  onSwipeRevealChanged: ((String?) -> Unit)? = null,
  onSwipeAction: ((SwipeFileAction) -> Unit)? = null,
) {
  val tokens = LocalAetherTokens.current
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  var menuExpanded by remember { mutableStateOf(false) }

  val canSwipeLeft = swipeGesturesEnabled && !selectionMode && leftSwipeAction != SwipeFileAction.NONE && onSwipeAction != null
  val canSwipeRight = swipeGesturesEnabled && !selectionMode && rightSwipeAction != SwipeFileAction.NONE && onSwipeAction != null
  val swipeEnabled = canSwipeLeft || canSwipeRight

  val maxRevealPx = remember(density) { with(density) { 96.dp.toPx() } }
  val activationPx = remember(density, swipeActivationDistanceDp, swipeSensitivity) {
    with(density) { (swipeActivationDistanceDp.coerceIn(28, 120) * swipeSensitivity.triggerRatio).dp.toPx() }
  }

  var dragOffsetPx by remember(item.uriString) { mutableFloatStateOf(0f) }

  LaunchedEffect(selectionMode, swipeEnabled) {
    if (selectionMode || !swipeEnabled) {
      dragOffsetPx = 0f
    }
  }

  LaunchedEffect(activeSwipedUri) {
    if (activeSwipedUri != null && activeSwipedUri != item.uriString && dragOffsetPx != 0f) {
      dragOffsetPx = 0f
    }
  }

  val animatedOffsetPx by animateFloatAsState(targetValue = dragOffsetPx, label = "row_swipe_offset")

  Box(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp)),
  ) {
    if (swipeEnabled && (animatedOffsetPx > 2f || animatedOffsetPx < -2f)) {
      Row(
        modifier = Modifier
          .matchParentSize()
          .background(tokens.surfaceElevated.copy(alpha = 0.72f))
          .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (canSwipeRight && animatedOffsetPx > 8f) {
          SwipeActionRevealButton(
            action = rightSwipeAction,
            isStarred = isStarred,
            onClick = {
              dragOffsetPx = 0f
              onSwipeRevealChanged?.invoke(null)
              onSwipeAction(rightSwipeAction)
            },
            modifier = Modifier.testTag("swipe_right_action_${item.name}"),
          )
        } else {
          Spacer(modifier = Modifier.width(1.dp))
        }

        if (canSwipeLeft && animatedOffsetPx < -8f) {
          SwipeActionRevealButton(
            action = leftSwipeAction,
            isStarred = isStarred,
            onClick = {
              dragOffsetPx = 0f
              onSwipeRevealChanged?.invoke(null)
              onSwipeAction(leftSwipeAction)
            },
            modifier = Modifier.testTag("swipe_left_action_${item.name}"),
          )
        }
      }
    }

    val dragState = rememberDraggableState { delta ->
      val minBound = if (canSwipeLeft) -maxRevealPx else 0f
      val maxBound = if (canSwipeRight) maxRevealPx else 0f
      dragOffsetPx = (dragOffsetPx + delta).coerceIn(minBound, maxBound)
    }

    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .offset { IntOffset(animatedOffsetPx.roundToInt(), 0) }
        .draggable(
          state = dragState,
          orientation = Orientation.Horizontal,
          enabled = swipeEnabled,
          onDragStopped = {
            val snapped = when {
              canSwipeRight && dragOffsetPx >= activationPx -> {
                if (gestureHapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onSwipeRevealChanged?.invoke(item.uriString)
                maxRevealPx
              }
              canSwipeLeft && dragOffsetPx <= -activationPx -> {
                if (gestureHapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onSwipeRevealChanged?.invoke(item.uriString)
                -maxRevealPx
              }
              else -> {
                if (activeSwipedUri == item.uriString) onSwipeRevealChanged?.invoke(null)
                0f
              }
            }
            dragOffsetPx = snapped
          },
        )
        .combinedClickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = ripple(),
          onClick = {
            if (dragOffsetPx != 0f) {
              dragOffsetPx = 0f
              onSwipeRevealChanged?.invoke(null)
            } else {
              onClick()
            }
          },
          onLongClick = if (longPressSelectionEnabled) {
            {
              if (gestureHapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              dragOffsetPx = 0f
              onLongClick()
            }
          } else null,
          onDoubleClick = if (doubleTapBehavior != FileDoubleTapBehavior.DISABLED && onDoubleTap != null) {
            {
              dragOffsetPx = 0f
              onDoubleTap()
            }
          } else null,
        )
        .testTag("file_row_${item.name}"),
      shape = RoundedCornerShape(16.dp),
      color = if (isSelected) tokens.primaryAccent.copy(alpha = 0.16f) else tokens.background,
      border = if (isSelected) BorderStroke(1.dp, tokens.primaryAccent.copy(alpha = 0.5f)) else null,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (selectionMode) {
          IconButton(onClick = onClick) {
            Icon(
              imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
              contentDescription = if (isSelected) "Selected" else "Not selected",
              tint = if (isSelected) tokens.primaryAccent else tokens.textSecondary,
            )
          }
        }

        FileThumbnail(
          item = item,
          thumbnailsEnabled = thumbnailsEnabled,
          size = 48.dp,
          imageThumbnailsEnabled = imageThumbnailsEnabled,
          videoThumbnailsEnabled = videoThumbnailsEnabled,
          thumbnailQuality = thumbnailQuality,
        )
        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = item.name,
            style = MaterialTheme.typography.titleSmall,
            color = tokens.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(2.dp))
          val meta = buildString {
            if (!item.isDirectory) {
              append(FormatUtils.formatBytes(item.sizeBytes))
              append(" · ")
            }
            if (item.durationMs > 0L) {
              append(FormatUtils.formatDuration(item.durationMs))
              append(" · ")
            }
            append(FormatUtils.formatDate(item.dateModifiedMillis))
          }
          Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (isStarred) {
          Icon(
            imageVector = Icons.Default.Star,
            contentDescription = "Starred",
            tint = tokens.warning,
            modifier = Modifier
              .padding(end = 4.dp)
              .size(16.dp),
          )
        }

        Box {
          IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.testTag("file_more_${item.name}"),
          ) {
            Icon(
              imageVector = Icons.Default.MoreVert,
              contentDescription = "More options for ${item.name}",
              tint = tokens.textSecondary,
            )
          }
          DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuItem(text = { Text("Open") }, onClick = { menuExpanded = false; onOpen() })
            if (!item.isDirectory) {
              DropdownMenuItem(text = { Text("Share") }, onClick = { menuExpanded = false; onShare() })
              DropdownMenuItem(
                text = { Text(if (isStarred) "Remove from Starred" else "Add to Starred") },
                onClick = { menuExpanded = false; onStarToggle() },
              )
              DropdownMenuItem(text = { Text("Move / Copy") }, onClick = { menuExpanded = false; onMoveOrCopy() })
              DropdownMenuItem(text = { Text("Move to Safe Folder") }, onClick = { menuExpanded = false; onMoveToSafeFolder() })
            }
            DropdownMenuItem(text = { Text("Rename") }, onClick = { menuExpanded = false; onRename() })
            DropdownMenuItem(text = { Text("Select") }, onClick = { menuExpanded = false; onLongClick() })
            DropdownMenuItem(text = { Text("Details") }, onClick = { menuExpanded = false; onInfo() })
            DropdownMenuItem(
              text = { Text("Move to Trash / Delete", color = tokens.danger) },
              onClick = { menuExpanded = false; onTrashOrDelete() },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SwipeActionRevealButton(
  action: SwipeFileAction,
  isStarred: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAetherTokens.current
  val (icon, label, tint) = when (action) {
    SwipeFileAction.STAR -> Triple(Icons.Default.Star, if (isStarred) "Unstar" else "Star", tokens.warning)
    SwipeFileAction.SHARE -> Triple(Icons.Default.Share, "Share", tokens.primaryAccent)
    SwipeFileAction.RENAME -> Triple(Icons.Default.DriveFileRenameOutline, "Rename", tokens.secondaryAccent)
    SwipeFileAction.COPY -> Triple(Icons.Default.ContentCopy, "Copy", tokens.primaryAccent)
    SwipeFileAction.MOVE -> Triple(Icons.AutoMirrored.Filled.DriveFileMove, "Move", tokens.primaryAccent)
    SwipeFileAction.INFO -> Triple(Icons.Default.Info, "Info", tokens.secondaryAccent)
    SwipeFileAction.TRASH -> Triple(Icons.Default.DeleteOutline, "Trash", tokens.danger)
    SwipeFileAction.NONE -> Triple(Icons.Default.Info, "", tokens.textSecondary)
  }

  Surface(
    onClick = onClick,
    modifier = modifier.height(48.dp),
    shape = RoundedCornerShape(12.dp),
    color = tint.copy(alpha = 0.18f),
    border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
      Text(text = label, style = MaterialTheme.typography.labelMedium, color = tint)
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileGridCard(
  item: FileItem,
  thumbnailsEnabled: Boolean,
  isSelected: Boolean,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
  imageThumbnailsEnabled: Boolean = true,
  videoThumbnailsEnabled: Boolean = true,
  thumbnailQuality: ThumbnailQuality = ThumbnailQuality.BALANCED,
  onLongClick: (() -> Unit)? = null,
  onDoubleClick: (() -> Unit)? = null,
  longPressSelectionEnabled: Boolean = true,
) {
  val tokens = LocalAetherTokens.current
  val haptic = LocalHapticFeedback.current
  Surface(
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .combinedClickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(),
        onClick = onClick,
        onLongClick = if (longPressSelectionEnabled && onLongClick != null) {
          {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onLongClick()
          }
        } else null,
        onDoubleClick = onDoubleClick,
      )
      .testTag("file_grid_${item.name}"),
    shape = RoundedCornerShape(16.dp),
    color = if (isSelected) tokens.primaryAccent.copy(alpha = 0.16f) else tokens.surfaceGlass,
    border = BorderStroke(
      width = 1.dp,
      color = if (isSelected) tokens.primaryAccent.copy(alpha = 0.55f) else tokens.borderSubtle,
    ),
    tonalElevation = tokens.cardElevation,
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(104.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(tokens.surfaceElevated),
        contentAlignment = Alignment.Center,
      ) {
        FileThumbnail(
          item = item,
          thumbnailsEnabled = thumbnailsEnabled,
          size = 104.dp,
          cornerRadius = 12.dp,
          imageThumbnailsEnabled = imageThumbnailsEnabled,
          videoThumbnailsEnabled = videoThumbnailsEnabled,
          thumbnailQuality = thumbnailQuality,
          fillContainer = true,
        )

        if (isSelected) {
          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = "Selected",
            tint = tokens.primaryAccent,
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(6.dp)
              .size(22.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = item.name,
            style = MaterialTheme.typography.labelLarge,
            color = tokens.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = if (item.isDirectory) "Folder" else FormatUtils.formatBytes(item.sizeBytes),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
          )
        }
        IconButton(onClick = onMoreClick) {
          Icon(
            imageVector = Icons.Default.MoreVert,
            contentDescription = "More options",
            tint = tokens.textSecondary,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@Composable
fun CategoryCard(
  summary: CategorySummary,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAetherTokens.current
  AetherGlassCard(
    onClick = onClick,
    modifier = modifier
      .fillMaxWidth()
      .testTag("category_card_${summary.category.name.lowercase()}"),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      CategoryIconBadge(category = summary.category, size = 42.dp)
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = summary.category.label,
          style = MaterialTheme.typography.titleSmall,
          color = tokens.textPrimary,
          maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        val sub = if (summary.category == FileCategory.APPS) {
          "${summary.itemCount} installed"
        } else if (summary.itemCount == 0) {
          "No items"
        } else {
          "${summary.itemCount} · ${FormatUtils.formatBytes(summary.totalBytes)}"
        }
        Text(
          text = sub,
          style = MaterialTheme.typography.bodySmall,
          color = tokens.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun CollectionCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAetherTokens.current
  AetherGlassCard(
    onClick = onClick,
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(imageVector = icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
      }
    }
  }
}

@Composable
fun StorageOverviewCard(
  volume: StorageVolumeInfo,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAetherTokens.current
  val ratio = if (volume.totalBytes > 0L) {
    (volume.usedBytes.toFloat() / volume.totalBytes.toFloat()).coerceIn(0f, 1f)
  } else 0f

  AetherGlassCard(
    onClick = onClick,
    modifier = modifier
      .fillMaxWidth()
      .testTag("storage_volume_${volume.id}"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(tokens.primaryAccent.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (volume.requiresSafAuthorization) Icons.Default.Lock else Icons.Default.Storage,
            contentDescription = volume.label,
            tint = tokens.primaryAccent,
            modifier = Modifier.size(20.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(text = volume.label, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
          val detail = when {
            volume.requiresSafAuthorization -> "Tap to grant SAF folder access"
            volume.totalBytes > 0L -> "${FormatUtils.formatBytes(volume.usedBytes)} used of ${FormatUtils.formatBytes(volume.totalBytes)}"
            else -> "Authorized SAF Directory"
          }
          Text(text = detail, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
        }
        if (volume.freeBytes > 0L) {
          Text(
            text = "${FormatUtils.formatBytes(volume.freeBytes)} free",
            style = MaterialTheme.typography.labelMedium,
            color = tokens.secondaryAccent,
          )
        }
      }
      if (volume.totalBytes > 0L) {
        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
          progress = { ratio },
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(999.dp)),
          color = if (ratio > 0.88f) tokens.warning else tokens.primaryAccent,
          trackColor = tokens.borderSubtle,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PermissionExplanationCard(
  isPartial: Boolean,
  hasAllFilesAccess: Boolean = false,
  isAllFilesAccessSupported: Boolean = false,
  onGrantClick: () -> Unit,
  onGrantAllFilesClick: () -> Unit = onGrantClick,
  onOpenSettingsClick: () -> Unit,
  onAuthorizeSafClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAetherTokens.current
  val title = when {
    hasAllFilesAccess -> "All Files Access Active"
    isPartial -> "Partial Media Access Active"
    isAllFilesAccessSupported -> "Complete File Access Recommended"
    else -> "Storage Access Needed"
  }
  val body = when {
    isPartial -> "You granted partial media access. Grant All Files Access for full shared-storage browsing (excluding OS-restricted /Android/data and /Android/obb), or authorize folders via SAF."
    isAllFilesAccessSupported -> "Grant All Files Access to browse shared folders, archives, APKs, and documents across storage—or use standard Media permissions and SAF folder selection."
    else -> "Grant media permissions to index your device photos, videos, audio, and downloads locally—or authorize individual folders directly."
  }

  AetherGlassCard(modifier = modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = tokens.primaryAccent)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = tokens.textPrimary,
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = body,
        style = MaterialTheme.typography.bodyMedium,
        color = tokens.textSecondary,
      )
      Spacer(modifier = Modifier.height(12.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (isAllFilesAccessSupported && !hasAllFilesAccess) {
          Button(
            onClick = onGrantAllFilesClick,
            colors = ButtonDefaults.buttonColors(containerColor = tokens.primaryAccent),
            modifier = Modifier.testTag("grant_all_files_access_button"),
          ) {
            Text("Grant All Files Access")
          }
        }
        Button(
          onClick = onGrantClick,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isAllFilesAccessSupported && !hasAllFilesAccess) tokens.surfaceElevated else tokens.primaryAccent,
          ),
          modifier = Modifier.testTag("grant_storage_permission_button"),
        ) {
          Text(if (isPartial) "Manage Media Access" else "Media Permissions")
        }
        OutlinedButton(
          onClick = onAuthorizeSafClick,
          modifier = Modifier.testTag("authorize_saf_folder_button"),
        ) {
          Text("Pick Folder (SAF)")
        }
        OutlinedButton(
          onClick = onOpenSettingsClick,
          modifier = Modifier.testTag("open_app_settings_button"),
        ) {
          Text("Open System Settings")
        }
      }
    }
  }
}

@Composable
fun EmptyStateView(
  icon: ImageVector,
  title: String,
  subtitle: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAetherTokens.current
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier = Modifier
        .size(64.dp)
        .clip(CircleShape)
        .background(tokens.primaryAccent.copy(alpha = 0.14f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(imageVector = icon, contentDescription = null, tint = tokens.primaryAccent, modifier = Modifier.size(32.dp))
    }
    Spacer(modifier = Modifier.height(16.dp))
    Text(text = title, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary, textAlign = TextAlign.Center)
    Spacer(modifier = Modifier.height(6.dp))
    Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary, textAlign = TextAlign.Center)
    if (actionLabel != null && onAction != null) {
      Spacer(modifier = Modifier.height(16.dp))
      Button(onClick = onAction) {
        Text(actionLabel)
      }
    }
  }
}

@Composable
fun LoadingStateView(message: String = "Loading…", modifier: Modifier = Modifier) {
  val tokens = LocalAetherTokens.current
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    CircularProgressIndicator(color = tokens.primaryAccent)
    Spacer(modifier = Modifier.height(12.dp))
    Text(text = message, style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
  }
}

@Composable
fun ErrorStateView(message: String, onRetry: (() -> Unit)? = null, modifier: Modifier = Modifier) {
  EmptyStateView(
    icon = Icons.Default.ErrorOutline,
    title = "Something went wrong",
    subtitle = message,
    actionLabel = if (onRetry != null) "Retry" else null,
    onAction = onRetry,
    modifier = modifier,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(
  selectedCount: Int,
  onClearSelection: () -> Unit,
  onSelectAll: () -> Unit,
  onShare: () -> Unit,
  onDelete: () -> Unit,
  onCopyOrMove: () -> Unit,
) {
  val tokens = LocalAetherTokens.current
  TopAppBar(
    title = { Text("$selectedCount selected", style = MaterialTheme.typography.titleMedium) },
    navigationIcon = {
      IconButton(
        onClick = onClearSelection,
        modifier = Modifier.testTag("selection_clear_button"),
      ) {
        Icon(Icons.Default.Close, contentDescription = "Exit selection mode")
      }
    },
    actions = {
      IconButton(
        onClick = onSelectAll,
        modifier = Modifier.testTag("selection_select_all_button"),
      ) {
        Icon(Icons.Default.CheckCircle, contentDescription = "Select all")
      }
      IconButton(
        onClick = onShare,
        modifier = Modifier.testTag("selection_share_button"),
      ) {
        Icon(Icons.Default.Share, contentDescription = "Share selected")
      }
      IconButton(
        onClick = onCopyOrMove,
        modifier = Modifier.testTag("selection_copy_move_button"),
      ) {
        Icon(Icons.Default.FolderOpen, contentDescription = "Copy or move selected")
      }
      IconButton(
        onClick = onDelete,
        modifier = Modifier.testTag("selection_delete_button"),
      ) {
        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete selected", tint = tokens.danger)
      }
    },
    colors = TopAppBarDefaults.topAppBarColors(
      containerColor = tokens.surfaceElevated,
      titleContentColor = tokens.textPrimary,
    ),
  )
}

@Composable
fun MiniAudioPlayerBar(
  track: AudioTrack,
  isPlaying: Boolean,
  onTogglePlayPause: () -> Unit,
  onNext: () -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAetherTokens.current
  Surface(
    onClick = onClick,
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 6.dp)
      .testTag("mini_audio_player"),
    shape = RoundedCornerShape(18.dp),
    color = tokens.surfaceElevated,
    border = BorderStroke(1.dp, tokens.primaryAccent.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier
        .background(
          Brush.horizontalGradient(
            listOf(tokens.primaryAccent.copy(alpha = 0.14f), Color.Transparent),
          ),
        )
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      CategoryIconBadge(category = FileCategory.AUDIO, size = 40.dp)
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.titleSmall,
          color = tokens.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = track.artist,
          style = MaterialTheme.typography.bodySmall,
          color = tokens.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(
        onClick = onTogglePlayPause,
        modifier = Modifier.testTag("mini_player_play_pause"),
      ) {
        Icon(
          imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
          contentDescription = if (isPlaying) "Pause" else "Play",
          tint = tokens.primaryAccent,
        )
      }
      IconButton(
        onClick = onNext,
        modifier = Modifier.testTag("mini_player_next"),
      ) {
        Icon(
          imageVector = Icons.Default.SkipNext,
          contentDescription = "Next track",
          tint = tokens.textPrimary,
        )
      }
    }
  }
}
