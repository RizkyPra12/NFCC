package com.heimdall.nfcc.ui.screens.chats

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn as AndroidxOptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.heimdall.nfcc.core.MediaCompressor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

data class EditedMediaPayload(
    val uri: Uri,
    val isVideo: Boolean,
    val caption: String,
    val editedBitmap: Bitmap? = null,
    val width: Int = 0,
    val height: Int = 0
)

private enum class EditorTool { NONE, CROP, DRAW }

private enum class CropAspect(val label: String, val ratio: Float?) {
    FREE("Bebas", null),
    ORIGINAL("Asli", null),
    SQUARE("1:1", 1f),
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_16_9("16:9", 16f / 9f)
}

private data class NormalizedCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val width: Float get() = (right - left).coerceAtLeast(0.01f)
    val height: Float get() = (bottom - top).coerceAtLeast(0.01f)
}

private enum class CropDragHandle { NONE, TL, TR, BL, BR, TOP, BOTTOM, LEFT, RIGHT, MOVE }

private data class DrawStroke(
    val points: List<Offset>,
    val color: Color,
    val widthRatio: Float = 0.011f
)

private data class TextSticker(
    val id: Long,
    val text: String,
    val color: Color,
    val position: Offset = Offset(0.5f, 0.5f)
)

private sealed interface EditorAction {
    data object Stroke : EditorAction
    data class Text(val id: Long) : EditorAction
}

private val EditorColors = listOf(
    Color.White,
    Color.Black,
    Color(0xFFE53935),
    Color(0xFFFDD835),
    Color(0xFF43A047),
    Color(0xFF1E88E5)
)

private val EditorScrim = Color(0xFF0B0B0F)
private val EditorBarScrim = Color(0xB30B0B0F)
private const val MaxBitmapDimension = 1920
private const val TextSizeRatio = 0.065f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaEditorOverlay(
    uri: Uri,
    isVideo: Boolean,
    onDismiss: () -> Unit,
    onSend: (EditedMediaPayload) -> Unit
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var caption by remember(uri) { mutableStateOf("") }
    var isSending by remember(uri) { mutableStateOf(false) }

    // Photo editing state
    var sourceBitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var loadFailed by remember(uri) { mutableStateOf(false) }
    var activeTool by remember(uri) { mutableStateOf(EditorTool.NONE) }
    var cropAspect by remember(uri) { mutableStateOf(CropAspect.FREE) }
    var cropNorm by remember(uri) { mutableStateOf(NormalizedCropRect()) }
    var selectedColor by remember(uri) { mutableStateOf(EditorColors[2]) }
    var strokes by remember(uri) { mutableStateOf<List<DrawStroke>>(emptyList()) }
    var activeStroke by remember(uri) { mutableStateOf<DrawStroke?>(null) }
    var textStickers by remember(uri) { mutableStateOf<List<TextSticker>>(emptyList()) }
    var undoStack by remember(uri) { mutableStateOf<List<EditorAction>>(emptyList()) }
    var showTextDialog by remember { mutableStateOf(false) }
    var nextStickerId by remember { mutableLongStateOf(1L) }

    LaunchedEffect(uri, isVideo) {
        if (!isVideo) {
            sourceBitmap = null
            loadFailed = false
            val loaded = withContext(Dispatchers.IO) {
                decodeDownsampledBitmap(context, uri, MaxBitmapDimension)
            }
            if (loaded != null) {
                sourceBitmap = loaded
            } else {
                loadFailed = true
            }
        }
    }

    val performUndo = {
        if (undoStack.isNotEmpty()) {
            val last = undoStack.last()
            undoStack = undoStack.dropLast(1)
            when (last) {
                EditorAction.Stroke -> {
                    if (strokes.isNotEmpty()) strokes = strokes.dropLast(1)
                }
                is EditorAction.Text -> {
                    textStickers = textStickers.filterNot { it.id == last.id }
                }
            }
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val handleSend = {
        if (!isSending) {
            if (isVideo) {
                onSend(
                    EditedMediaPayload(
                        uri = uri,
                        isVideo = true,
                        caption = caption.trim()
                    )
                )
            } else {
                val bmp = sourceBitmap
                if (bmp != null) {
                    isSending = true
                    val cropSnapshot = cropNorm
                    val strokesSnapshot = strokes
                    val stickersSnapshot = textStickers
                    val trimmedCaption = caption.trim()
                    scope.launch {
                        val baked = withContext(Dispatchers.Default) {
                            bakeEditedBitmap(
                                source = bmp,
                                cropNorm = cropSnapshot,
                                strokes = strokesSnapshot,
                                stickers = stickersSnapshot
                            )
                        }
                        isSending = false
                        onSend(
                            EditedMediaPayload(
                                uri = uri,
                                isVideo = false,
                                caption = trimmedCaption,
                                editedBitmap = baked,
                                width = baked.width,
                                height = baked.height
                            )
                        )
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorScrim)
    ) {
        // Main media canvas
        if (isVideo) {
            VideoPreviewPlayer(
                uri = uri,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 68.dp, bottom = 96.dp)
            )
        } else {
            PhotoEditorCanvas(
                bitmap = sourceBitmap,
                loadFailed = loadFailed,
                cropNorm = cropNorm,
                onCropChange = { cropNorm = it },
                activeTool = activeTool,
                drawColor = selectedColor,
                strokes = strokes,
                activeStroke = activeStroke,
                textStickers = textStickers,
                onStrokeStart = { pt ->
                    activeStroke = DrawStroke(points = listOf(pt), color = selectedColor)
                },
                onStrokeAppend = { pt ->
                    activeStroke = activeStroke?.let { it.copy(points = it.points + pt) }
                },
                onStrokeEnd = {
                    val finished = activeStroke
                    activeStroke = null
                    if (finished != null && finished.points.size >= 2) {
                        strokes = strokes + finished
                        undoStack = undoStack + EditorAction.Stroke
                    }
                },
                onStickerMove = { id, newPos ->
                    textStickers = textStickers.map {
                        if (it.id == id) it.copy(position = newPos) else it
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 72.dp, bottom = 140.dp)
            )
        }

        // Top toolbar
        Surface(
            color = EditorBarScrim,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup"
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                if (!isVideo) {
                    val canUndo = undoStack.isNotEmpty()
                    IconButton(
                        onClick = { performUndo() },
                        enabled = canUndo,
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = Color.White,
                            disabledContentColor = Color.White.copy(alpha = 0.35f)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Urungkan"
                        )
                    }
                    IconButton(
                        onClick = {
                            activeTool = if (activeTool == EditorTool.CROP) EditorTool.NONE else EditorTool.CROP
                        },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = if (activeTool == EditorTool.CROP) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Transparent
                            },
                            contentColor = if (activeTool == EditorTool.CROP) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                Color.White
                            }
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Crop,
                            contentDescription = "Potong"
                        )
                    }
                    IconButton(
                        onClick = {
                            activeTool = if (activeTool == EditorTool.DRAW) EditorTool.NONE else EditorTool.DRAW
                        },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = if (activeTool == EditorTool.DRAW) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Transparent
                            },
                            contentColor = if (activeTool == EditorTool.DRAW) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                Color.White
                            }
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Brush,
                            contentDescription = "Gambar"
                        )
                    }
                    IconButton(
                        onClick = {
                            activeTool = EditorTool.NONE
                            showTextDialog = true
                        },
                        colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TextFields,
                            contentDescription = "Teks"
                        )
                    }
                }
            }
        }

        // Bottom controls (optional tool strip + caption input + Send)
        Surface(
            color = EditorBarScrim,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isVideo && activeTool == EditorTool.CROP) {
                    CropAspectRow(
                        selected = cropAspect,
                        onSelect = { aspect ->
                            cropAspect = aspect
                            val bmp = sourceBitmap
                            cropNorm = if (bmp == null || aspect == CropAspect.FREE || aspect == CropAspect.ORIGINAL) {
                                NormalizedCropRect()
                            } else {
                                normalizedFromAspect(bmp.width, bmp.height, aspect.ratio)
                            }
                        }
                    )
                } else if (!isVideo && activeTool == EditorTool.DRAW) {
                    ColorSwatchRow(
                        selectedColor = selectedColor,
                        onSelect = { selectedColor = it }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        placeholder = {
                            Text(
                                text = "Tambah keterangan...",
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.White.copy(alpha = 0.12f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.10f),
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = Color.Transparent,
                            cursorColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    Button(
                        onClick = handleSend,
                        enabled = !isSending && (isVideo || sourceBitmap != null),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "Kirim")
                        }
                    }
                }
            }
        }
    }

    if (showTextDialog) {
        AddTextStickerDialog(
            initialColor = selectedColor,
            onDismiss = { showTextDialog = false },
            onAdd = { text, color ->
                val id = nextStickerId++
                selectedColor = color
                textStickers = textStickers + TextSticker(
                    id = id,
                    text = text,
                    color = color,
                    position = Offset(0.5f, 0.5f)
                )
                undoStack = undoStack + EditorAction.Text(id)
                showTextDialog = false
            }
        )
    }
}

@AndroidxOptIn(UnstableApi::class)
@Composable
private fun VideoPreviewPlayer(
    uri: Uri,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(uri) {
        onDispose {
            player.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = true
            }
        },
        update = { view ->
            if (view.player !== player) {
                view.player = player
            }
        },
        modifier = modifier
    )
}

@Composable
private fun PhotoEditorCanvas(
    bitmap: Bitmap?,
    loadFailed: Boolean,
    cropNorm: NormalizedCropRect,
    onCropChange: (NormalizedCropRect) -> Unit,
    activeTool: EditorTool,
    drawColor: Color,
    strokes: List<DrawStroke>,
    activeStroke: DrawStroke?,
    textStickers: List<TextSticker>,
    onStrokeStart: (Offset) -> Unit,
    onStrokeAppend: (Offset) -> Unit,
    onStrokeEnd: () -> Unit,
    onStickerMove: (Long, Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier.onSizeChanged { containerSize = it },
        contentAlignment = Alignment.Center
    ) {
        if (loadFailed) {
            Text(
                text = "Gagal memuat gambar",
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyLarge
            )
            return@Box
        }

        if (bitmap == null) {
            CircularProgressIndicator(color = Color.White)
            return@Box
        }

        val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
        val isCropping = activeTool == EditorTool.CROP
        val cropRect = remember(bitmap, cropNorm, isCropping) {
            if (isCropping) {
                Rect(0, 0, bitmap.width, bitmap.height)
            } else {
                toPixelCropRect(bitmap.width, bitmap.height, cropNorm)
            }
        }
        val displayRect = remember(containerSize, cropRect) {
            computeFittedRect(
                containerW = containerSize.width.toFloat(),
                containerH = containerSize.height.toFloat(),
                contentW = cropRect.width().toFloat(),
                contentH = cropRect.height().toFloat()
            )
        }
        val minCropFrac = 0.12f
        val handleRadiusPx = with(density) { 32.dp.toPx() }
        var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }
        var latestCrop by remember { mutableStateOf(cropNorm) }
        latestCrop = cropNorm

        val interactionModifier = when {
            activeTool == EditorTool.DRAW && displayRect.width > 0f && displayRect.height > 0f -> {
                Modifier.pointerInput(activeTool, drawColor, displayRect) {
                    detectDragGestures(
                        onDragStart = { pos ->
                            onStrokeStart(toNormalized(pos, displayRect))
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            onStrokeAppend(toNormalized(change.position, displayRect))
                        },
                        onDragEnd = onStrokeEnd,
                        onDragCancel = onStrokeEnd
                    )
                }
            }
            isCropping && displayRect.width > 0f && displayRect.height > 0f -> {
                Modifier.pointerInput(activeTool, displayRect) {
                    detectDragGestures(
                        onDragStart = { pos ->
                            val c = latestCrop
                            val l = displayRect.left + c.left * displayRect.width
                            val t = displayRect.top + c.top * displayRect.height
                            val r = displayRect.left + c.right * displayRect.width
                            val b = displayRect.top + c.bottom * displayRect.height
                            fun near(ax: Float, ay: Float): Boolean {
                                val dx = pos.x - ax
                                val dy = pos.y - ay
                                return dx * dx + dy * dy <= handleRadiusPx * handleRadiusPx
                            }
                            activeHandle = when {
                                near(l, t) -> CropDragHandle.TL
                                near(r, t) -> CropDragHandle.TR
                                near(l, b) -> CropDragHandle.BL
                                near(r, b) -> CropDragHandle.BR
                                pos.x in l..r && kotlin.math.abs(pos.y - t) <= handleRadiusPx -> CropDragHandle.TOP
                                pos.x in l..r && kotlin.math.abs(pos.y - b) <= handleRadiusPx -> CropDragHandle.BOTTOM
                                pos.y in t..b && kotlin.math.abs(pos.x - l) <= handleRadiusPx -> CropDragHandle.LEFT
                                pos.y in t..b && kotlin.math.abs(pos.x - r) <= handleRadiusPx -> CropDragHandle.RIGHT
                                pos.x in l..r && pos.y in t..b -> CropDragHandle.MOVE
                                else -> CropDragHandle.NONE
                            }
                        },
                        onDrag = { change, drag ->
                            if (activeHandle == CropDragHandle.NONE) return@detectDragGestures
                            change.consume()
                            val dx = drag.x / displayRect.width
                            val dy = drag.y / displayRect.height
                            val c = latestCrop
                            val updated = when (activeHandle) {
                                CropDragHandle.TL -> c.copy(
                                    left = (c.left + dx).coerceIn(0f, c.right - minCropFrac),
                                    top = (c.top + dy).coerceIn(0f, c.bottom - minCropFrac)
                                )
                                CropDragHandle.TR -> c.copy(
                                    right = (c.right + dx).coerceIn(c.left + minCropFrac, 1f),
                                    top = (c.top + dy).coerceIn(0f, c.bottom - minCropFrac)
                                )
                                CropDragHandle.BL -> c.copy(
                                    left = (c.left + dx).coerceIn(0f, c.right - minCropFrac),
                                    bottom = (c.bottom + dy).coerceIn(c.top + minCropFrac, 1f)
                                )
                                CropDragHandle.BR -> c.copy(
                                    right = (c.right + dx).coerceIn(c.left + minCropFrac, 1f),
                                    bottom = (c.bottom + dy).coerceIn(c.top + minCropFrac, 1f)
                                )
                                CropDragHandle.TOP -> c.copy(top = (c.top + dy).coerceIn(0f, c.bottom - minCropFrac))
                                CropDragHandle.BOTTOM -> c.copy(bottom = (c.bottom + dy).coerceIn(c.top + minCropFrac, 1f))
                                CropDragHandle.LEFT -> c.copy(left = (c.left + dx).coerceIn(0f, c.right - minCropFrac))
                                CropDragHandle.RIGHT -> c.copy(right = (c.right + dx).coerceIn(c.left + minCropFrac, 1f))
                                CropDragHandle.MOVE -> {
                                    val w = c.width
                                    val h = c.height
                                    val nl = (c.left + dx).coerceIn(0f, 1f - w)
                                    val nt = (c.top + dy).coerceIn(0f, 1f - h)
                                    NormalizedCropRect(nl, nt, nl + w, nt + h)
                                }
                                CropDragHandle.NONE -> c
                            }
                            latestCrop = updated
                            onCropChange(updated)
                        },
                        onDragEnd = { activeHandle = CropDragHandle.NONE },
                        onDragCancel = { activeHandle = CropDragHandle.NONE }
                    )
                }
            }
            else -> Modifier
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(interactionModifier)
        ) {
            if (displayRect.width <= 0f || displayRect.height <= 0f) return@Canvas

            drawImage(
                image = imageBitmap,
                srcOffset = IntOffset(cropRect.left, cropRect.top),
                srcSize = IntSize(cropRect.width(), cropRect.height()),
                dstOffset = IntOffset(displayRect.left.roundToInt(), displayRect.top.roundToInt()),
                dstSize = IntSize(displayRect.width.roundToInt(), displayRect.height.roundToInt())
            )

            if (isCropping) {
                val cl = displayRect.left + cropNorm.left * displayRect.width
                val ct = displayRect.top + cropNorm.top * displayRect.height
                val cr = displayRect.left + cropNorm.right * displayRect.width
                val cb = displayRect.top + cropNorm.bottom * displayRect.height
                val scrim = Color.Black.copy(alpha = 0.58f)
                // Outside dimmed scrim
                drawRect(scrim, Offset(displayRect.left, displayRect.top), androidx.compose.ui.geometry.Size(displayRect.width, (ct - displayRect.top).coerceAtLeast(0f)))
                drawRect(scrim, Offset(displayRect.left, cb), androidx.compose.ui.geometry.Size(displayRect.width, (displayRect.top + displayRect.height - cb).coerceAtLeast(0f)))
                drawRect(scrim, Offset(displayRect.left, ct), androidx.compose.ui.geometry.Size((cl - displayRect.left).coerceAtLeast(0f), (cb - ct).coerceAtLeast(0f)))
                drawRect(scrim, Offset(cr, ct), androidx.compose.ui.geometry.Size((displayRect.left + displayRect.width - cr).coerceAtLeast(0f), (cb - ct).coerceAtLeast(0f)))
                // Border & rule-of-thirds grid
                val gridColor = Color.White.copy(alpha = 0.4f)
                val thirdW = (cr - cl) / 3f
                val thirdH = (cb - ct) / 3f
                drawLine(gridColor, Offset(cl + thirdW, ct), Offset(cl + thirdW, cb), strokeWidth = 1.5f)
                drawLine(gridColor, Offset(cl + thirdW * 2f, ct), Offset(cl + thirdW * 2f, cb), strokeWidth = 1.5f)
                drawLine(gridColor, Offset(cl, ct + thirdH), Offset(cr, ct + thirdH), strokeWidth = 1.5f)
                drawLine(gridColor, Offset(cl, ct + thirdH * 2f), Offset(cr, ct + thirdH * 2f), strokeWidth = 1.5f)
                drawRect(
                    color = Color.White,
                    topLeft = Offset(cl, ct),
                    size = androidx.compose.ui.geometry.Size((cr - cl).coerceAtLeast(1f), (cb - ct).coerceAtLeast(1f)),
                    style = Stroke(width = 3f)
                )
                // Bold L-corner handles
                val arm = 28f
                val hw = 7f
                drawLine(Color.White, Offset(cl, ct), Offset(cl + arm, ct), hw)
                drawLine(Color.White, Offset(cl, ct), Offset(cl, ct + arm), hw)
                drawLine(Color.White, Offset(cr, ct), Offset(cr - arm, ct), hw)
                drawLine(Color.White, Offset(cr, ct), Offset(cr, ct + arm), hw)
                drawLine(Color.White, Offset(cl, cb), Offset(cl + arm, cb), hw)
                drawLine(Color.White, Offset(cl, cb), Offset(cl, cb - arm), hw)
                drawLine(Color.White, Offset(cr, cb), Offset(cr - arm, cb), hw)
                drawLine(Color.White, Offset(cr, cb), Offset(cr, cb - arm), hw)
            }

            val minDim = min(displayRect.width, displayRect.height)
            val allStrokes = if (activeStroke != null) strokes + activeStroke else strokes
            allStrokes.forEach { stroke ->
                if (stroke.points.size < 2) return@forEach
                val path = Path().apply {
                    val first = fromNormalized(stroke.points.first(), displayRect)
                    moveTo(first.x, first.y)
                    for (i in 1 until stroke.points.size) {
                        val pt = fromNormalized(stroke.points[i], displayRect)
                        lineTo(pt.x, pt.y)
                    }
                }
                drawPath(
                    path = path,
                    color = stroke.color,
                    style = Stroke(
                        width = stroke.widthRatio * minDim,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        // Draggable text stickers
        if (displayRect.width > 0f && displayRect.height > 0f) {
            val minDim = min(displayRect.width, displayRect.height)
            val fontSp = with(density) { (minDim * TextSizeRatio).toSp().value.coerceAtLeast(12f).sp }

            textStickers.forEach { sticker ->
                var measuredWidth by remember(sticker.id) { mutableFloatStateOf(0f) }
                var measuredHeight by remember(sticker.id) { mutableFloatStateOf(0f) }
                val latestPosition by rememberUpdatedState(sticker.position)

                val centerPx = fromNormalized(sticker.position, displayRect)
                val offsetX = (centerPx.x - measuredWidth / 2f).roundToInt()
                val offsetY = (centerPx.y - measuredHeight / 2f).roundToInt()

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset(offsetX, offsetY) }
                        .onSizeChanged {
                            measuredWidth = it.width.toFloat()
                            measuredHeight = it.height.toFloat()
                        }
                        .pointerInput(sticker.id, displayRect) {
                            var dragPos = Offset.Zero
                            detectDragGestures(
                                onDragStart = {
                                    dragPos = fromNormalized(latestPosition, displayRect)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragPos += dragAmount
                                    val normalized = toNormalized(dragPos, displayRect)
                                    onStickerMove(
                                        sticker.id,
                                        Offset(
                                            x = normalized.x.coerceIn(0.05f, 0.95f),
                                            y = normalized.y.coerceIn(0.05f, 0.95f)
                                        )
                                    )
                                }
                            )
                        }
                ) {
                    Text(
                        text = sticker.text,
                        color = sticker.color,
                        fontSize = fontSp,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.7f),
                                offset = Offset(2f, 2f),
                                blurRadius = 6f
                            )
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CropAspectRow(
    selected: CropAspect,
    onSelect: (CropAspect) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val options = CropAspect.entries
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, aspect ->
            val isSelected = selected == aspect
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = isSelected,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(aspect)
                },
                shapes = shapes,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
            ) {
                Text(
                    text = aspect.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ColorSwatchRow(
    selectedColor: Color,
    onSelect: (Color) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditorColors.forEach { color ->
            val isSelected = color == selectedColor
            Box(
                modifier = Modifier
                    .size(if (isSelected) 34.dp else 28.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (isSelected) 3.dp else 1.5.dp,
                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.45f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(color) }
            )
        }
    }
}

@Composable
private fun AddTextStickerDialog(
    initialColor: Color,
    onDismiss: () -> Unit,
    onAdd: (String, Color) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Tambah Teks") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(text = "Tulis teks...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ColorSwatchRow(
                    selectedColor = color,
                    onSelect = { color = it }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = text.trim()
                    if (trimmed.isNotEmpty()) onAdd(trimmed, color)
                },
                enabled = text.trim().isNotEmpty()
            ) {
                Text(text = "Tambah")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Batal")
            }
        }
    )
}

private data class FloatRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
)

private fun computeFittedRect(
    containerW: Float,
    containerH: Float,
    contentW: Float,
    contentH: Float
): FloatRect {
    if (containerW <= 0f || containerH <= 0f || contentW <= 0f || contentH <= 0f) {
        return FloatRect(0f, 0f, 0f, 0f)
    }
    val scale = min(containerW / contentW, containerH / contentH)
    val drawnW = contentW * scale
    val drawnH = contentH * scale
    return FloatRect(
        left = (containerW - drawnW) / 2f,
        top = (containerH - drawnH) / 2f,
        width = drawnW,
        height = drawnH
    )
}

private fun toPixelCropRect(srcW: Int, srcH: Int, norm: NormalizedCropRect): Rect {
    if (srcW <= 0 || srcH <= 0) return Rect(0, 0, srcW, srcH)
    val l = (norm.left * srcW).roundToInt().coerceIn(0, (srcW - 1).coerceAtLeast(0))
    val t = (norm.top * srcH).roundToInt().coerceIn(0, (srcH - 1).coerceAtLeast(0))
    val r = (norm.right * srcW).roundToInt().coerceIn(l + 1, srcW.coerceAtLeast(l + 1))
    val b = (norm.bottom * srcH).roundToInt().coerceIn(t + 1, srcH.coerceAtLeast(t + 1))
    return Rect(l, t, r, b)
}

private fun normalizedFromAspect(srcW: Int, srcH: Int, targetRatio: Float?): NormalizedCropRect {
    if (targetRatio == null || srcW <= 0 || srcH <= 0) return NormalizedCropRect()
    val srcRatio = srcW.toFloat() / srcH.toFloat()
    return if (srcRatio > targetRatio) {
        val wFrac = (targetRatio / srcRatio).coerceIn(0.12f, 1f)
        val l = (1f - wFrac) / 2f
        NormalizedCropRect(l, 0f, l + wFrac, 1f)
    } else {
        val hFrac = (srcRatio / targetRatio).coerceIn(0.12f, 1f)
        val t = (1f - hFrac) / 2f
        NormalizedCropRect(0f, t, 1f, t + hFrac)
    }
}

private fun toNormalized(pos: Offset, rect: FloatRect): Offset {
    if (rect.width <= 0f || rect.height <= 0f) return Offset.Zero
    return Offset(
        x = ((pos.x - rect.left) / rect.width).coerceIn(0f, 1f),
        y = ((pos.y - rect.top) / rect.height).coerceIn(0f, 1f)
    )
}

private fun fromNormalized(norm: Offset, rect: FloatRect): Offset = Offset(
    x = rect.left + norm.x * rect.width,
    y = rect.top + norm.y * rect.height
)

private fun bakeEditedBitmap(
    source: Bitmap,
    cropNorm: NormalizedCropRect,
    strokes: List<DrawStroke>,
    stickers: List<TextSticker>
): Bitmap {
    val cropRect = toPixelCropRect(source.width, source.height, cropNorm)
    val outW = cropRect.width()
    val outH = cropRect.height()
    val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(outBitmap)

    val srcPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    canvas.drawBitmap(source, cropRect, Rect(0, 0, outW, outH), srcPaint)

    val minDim = min(outW, outH).toFloat()

    // Draw strokes
    strokes.forEach { stroke ->
        if (stroke.points.size < 2) return@forEach
        val path = android.graphics.Path().apply {
            moveTo(stroke.points.first().x * outW, stroke.points.first().y * outH)
            for (i in 1 until stroke.points.size) {
                lineTo(stroke.points[i].x * outW, stroke.points[i].y * outH)
            }
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = stroke.color.toArgb()
            strokeWidth = stroke.widthRatio * minDim
        }
        canvas.drawPath(path, paint)
    }

    // Draw text stickers
    if (stickers.isNotEmpty()) {
        val textSizePx = (minDim * TextSizeRatio).coerceAtLeast(24f)
        stickers.forEach { sticker ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sticker.color.toArgb()
                textSize = textSizePx
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                setShadowLayer(
                    textSizePx * 0.12f,
                    textSizePx * 0.04f,
                    textSizePx * 0.04f,
                    android.graphics.Color.argb(180, 0, 0, 0)
                )
            }
            val cx = sticker.position.x * outW
            val cy = sticker.position.y * outH
            val baseline = cy - (paint.descent() + paint.ascent()) / 2f
            canvas.drawText(sticker.text, cx, baseline, paint)
        }
    }

    return outBitmap
}

private fun decodeDownsampledBitmap(
    context: Context,
    uri: Uri,
    maxDimension: Int
): Bitmap? = MediaCompressor.decodeOrientedBitmap(context, uri, maxDimension).also { bmp ->
    if (bmp == null) {
        Log.e("MediaEditorOverlay", "Failed to decode bitmap for uri=$uri")
    }
}
