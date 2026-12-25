package com.salticusteam.vifi.feature.structuredexam

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.memory.MemoryCache
import coil.request.ImageRequest
import com.salticusteam.vifi.R
import com.salticusteam.vifi.core.designsystem.theme.VifiAlwaysBlack
import com.salticusteam.vifi.core.designsystem.theme.VifiAlwaysWhite
import com.salticusteam.vifi.core.model.QuestionFigure
import com.salticusteam.vifi.feature.examviewer.ImmersiveSystemBarsEffect
import me.saket.telephoto.zoomable.DoubleClickToZoomListener
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.coil.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState

/** A question figure opened by a tap on it; [number] is its 1-based position in its question. */
internal data class OpenedFigure(val figure: QuestionFigure, val number: Int) {
    companion object {
        /** Keeps the open figure across rotation and process death (a bundle holds no `null` size: 0 is unknown). */
        val Saver: Saver<OpenedFigure?, Any> = Saver(
            save = { opened ->
                opened?.let { arrayListOf(it.figure.storagePath, it.figure.width ?: 0, it.figure.height ?: 0, it.number) }
            },
            restore = { saved ->
                val (path, width, height, number) = saved as List<*>
                OpenedFigure(
                    figure = QuestionFigure(
                        storagePath = path as String,
                        width = (width as Int).takeIf { it > 0 },
                        height = (height as Int).takeIf { it > 0 },
                    ),
                    number = number as Int,
                )
            },
        )
    }
}

/**
 * Hosts a screen of question cards and the figure opened from one of them (4.3.0): [content] gets the callback for
 * `QuestionCard.onOpenFigure`. The viewer is drawn over [content] in the same window, so the screen's
 * `ScreenCaptureProtection` — which must wrap this host — covers it too (a dialog would have its own window).
 */
@Composable
fun QuestionFigureHost(
    figureImages: QuestionFigureImages,
    onViewerShown: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (onOpenFigure: (figure: QuestionFigure, number: Int) -> Unit) -> Unit,
) {
    var opened by rememberSaveable(stateSaver = OpenedFigure.Saver) { mutableStateOf<OpenedFigure?>(null) }
    val current = opened
    val url = current?.let { figureImages.url(it.figure) }
    val loader = figureImages.imageLoader
    val isOpen = current != null && url != null && loader != null

    Box(modifier = modifier.fillMaxSize()) {
        // TalkBack must not reach the cards under the open figure.
        Box(modifier = if (isOpen) Modifier.clearAndSetSemantics {} else Modifier) {
            content { figure, number -> opened = OpenedFigure(figure, number) }
        }
        if (current != null && url != null && loader != null) {
            LaunchedEffect(Unit) { onViewerShown() }
            QuestionFigureViewer(opened = current, url = url, imageLoader = loader, onClose = { opened = null })
        }
    }
}

/**
 * One question figure full screen on black (iOS `QuestionFigureViewer`): pinch 1–5×, double tap toggles 2.5× at the
 * tapped point. The card's image is shown at once, then the sharp, sub-sampled one.
 */
@Composable
internal fun QuestionFigureViewer(opened: OpenedFigure, url: String, imageLoader: ImageLoader, onClose: () -> Unit) {
    val context = LocalContext.current
    val figure = opened.figure
    var hasFailed by remember(url) { mutableStateOf(false) }
    val fullKey = figure.storagePath + "#full"
    val request = remember(url) {
        ImageRequest.Builder(context)
            .data(url)
            .memoryCacheKey(fullKey)
            .placeholderMemoryCacheKey(figure.storagePath)
            .diskCacheKey(figure.storagePath)
            .listener(onStart = { hasFailed = false }, onError = { _, _ -> hasFailed = true })
            .build()
    }

    BackHandler(onBack = onClose)
    ImmersiveSystemBarsEffect(hidden = true)
    // The large bitmap is not kept once closed; the bytes stay in the disk cache.
    DisposableEffect(fullKey) {
        onDispose { imageLoader.memoryCache?.remove(MemoryCache.Key(fullKey)) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VifiAlwaysBlack)
            // Keeps touches from reaching the cards underneath while the figure loads.
            .pointerInput(Unit) {}
            .testTag("questions.figureViewer"),
        contentAlignment = Alignment.Center,
    ) {
        val fitScale = figure.enlargementToFit(constraints.maxWidth, constraints.maxHeight)
        val imageState = rememberZoomableImageState(
            rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = MAX_ZOOM * fitScale)),
        )
        ZoomableAsyncImage(
            model = request,
            contentDescription = stringResource(R.string.structured_exam_figure_number, opened.number),
            imageLoader = imageLoader,
            state = imageState,
            onDoubleClick = DoubleClickToZoomListener.cycle(maxZoomFactor = DOUBLE_TAP_ZOOM * fitScale),
            modifier = Modifier.fillMaxSize().testTag("questions.figureViewer.image"),
        )
        when {
            imageState.isImageDisplayed || imageState.isPlaceholderDisplayed -> Unit
            hasFailed -> Text(
                text = stringResource(R.string.structured_exam_figure_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = VifiAlwaysWhite,
            )
            else -> CircularProgressIndicator(color = VifiAlwaysWhite)
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopStart)
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                // Dark enough to stay visible over a zoomed figure, which is white under the button.
                .background(VifiAlwaysBlack.copy(alpha = CLOSE_SURFACE_ALPHA), CircleShape)
                .testTag("questions.figureViewer.close"),
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.cd_exam_viewer_close),
                tint = VifiAlwaysWhite,
            )
        }
    }
}

/**
 * How much the figure is enlarged to fill a [maxWidth] × [maxHeight] px screen, at least 1. Telephoto's zoom factors
 * are relative to the image's own pixels, so a small figure would otherwise hardly zoom beyond the screen.
 */
internal fun QuestionFigure.enlargementToFit(maxWidth: Int, maxHeight: Int): Float {
    val w = width
    val h = height
    if (w == null || h == null || w <= 0 || h <= 0 || maxWidth <= 0 || maxHeight <= 0) return 1f
    return minOf(maxWidth.toFloat() / w, maxHeight.toFloat() / h).coerceAtLeast(1f)
}

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f
private const val CLOSE_SURFACE_ALPHA = 0.7f
