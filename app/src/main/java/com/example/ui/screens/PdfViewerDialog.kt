package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.rememberSilkyFlingBehavior
import com.example.ui.components.rememberSmoothScrollConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private const val A4_ASPECT_RATIO = 595f / 842f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfPreviewScreen(
    pdfFile: File,
    periodTitle: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit,
    onOpenExternal: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    var pageCount by remember(pdfFile) { mutableIntStateOf(0) }
    var loadError by remember(pdfFile) { mutableStateOf<String?>(null) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    val pageBitmaps = remember(pdfFile) { mutableStateMapOf<Int, ImageBitmap>() }
    val pageRenderWidths = remember(pdfFile) { mutableStateMapOf<Int, Int>() }
    val desiredRenderWidth = when {
        zoomScale > 2.0f -> 2800
        zoomScale > 1.35f -> 2200
        else -> 1650
    }

    var descriptor by remember(pdfFile) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var renderer by remember(pdfFile) { mutableStateOf<PdfRenderer?>(null) }
    val renderMutex = remember(pdfFile) { Mutex() }
    var isDisposed by remember(pdfFile) { mutableStateOf(false) }

    DisposableEffect(pdfFile) {
        onDispose {
            isDisposed = true
            val currentRenderer = renderer
            val currentDescriptor = descriptor
            renderer = null
            descriptor = null
            pageBitmaps.clear()
            pageRenderWidths.clear()
            try {
                currentRenderer?.close()
            } catch (_: Exception) {
            }
            try {
                currentDescriptor?.close()
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(pdfFile) {
        withContext(Dispatchers.IO) {
            runCatching {
                val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val pdfRenderer = PdfRenderer(pfd)
                val total = pdfRenderer.pageCount
                withContext(Dispatchers.Main) {
                    if (isDisposed) {
                        runCatching { pdfRenderer.close() }
                        runCatching { pfd.close() }
                        return@withContext
                    }
                    descriptor = pfd
                    renderer = pdfRenderer
                    pageCount = total
                }
                if (isDisposed) return@withContext

                val eagerLimit = minOf(total, 1)
                val initialWidth = 1650
                for (idx in 0 until eagerLimit) {
                    if (isDisposed || (pageRenderWidths[idx] ?: 0) >= initialWidth) continue
                    val bmp = renderMutex.withLock {
                        if (isDisposed) null
                        else renderPageBitmap(pdfRenderer, idx, targetWidth = initialWidth)
                    }
                    if (bmp != null && !isDisposed) {
                        withContext(Dispatchers.Main) {
                            if (!isDisposed) {
                                pageBitmaps[idx] = bmp.asImageBitmap()
                                pageRenderWidths[idx] = initialWidth
                            }
                        }
                    }
                }
            }.onFailure { err ->
                if (!isDisposed) {
                    withContext(Dispatchers.Main) {
                        loadError = err.localizedMessage ?: "Unable to preview PDF file"
                    }
                }
            }
        }
    }

    val listState = rememberLazyListState()
    val smoothScroll = rememberSmoothScrollConnection(listState)
    val silkyFling = rememberSilkyFlingBehavior(smoothScroll)
    val currentPageDisplay by remember(pageCount) {
        derivedStateOf {
            if (pageCount <= 0) 0 else (listState.firstVisibleItemIndex + 1).coerceIn(1, pageCount)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("pdf_viewer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Reports"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "PDF Statement Preview",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = periodTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onSharePdf,
                        modifier = Modifier.testTag("pdf_viewer_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share PDF"
                        )
                    }
                    IconButton(
                        onClick = onOpenExternal,
                        modifier = Modifier.testTag("pdf_viewer_open_external_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open in external PDF app"
                        )
                    }
                }
            )
        },
        bottomBar = {
            // Lifted floating action bar inside Reports scaffold (always cleanly above bottom nav)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 14.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { zoomScale = (zoomScale - 0.35f).coerceAtLeast(1f) },
                                enabled = zoomScale > 1.05f,
                                modifier = Modifier.testTag("pdf_viewer_zoom_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ZoomOut,
                                    contentDescription = "Zoom out"
                                )
                            }
                            Text(
                                text = "${(zoomScale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )
                            IconButton(
                                onClick = { zoomScale = (zoomScale + 0.35f).coerceAtMost(3.0f) },
                                enabled = zoomScale < 2.95f,
                                modifier = Modifier.testTag("pdf_viewer_zoom_in_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ZoomIn,
                                    contentDescription = "Zoom in"
                                )
                            }
                        }

                        Button(
                            onClick = onSavePdf,
                            enabled = !isSaving && pageCount > 0,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("pdf_viewer_save_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save PDF")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            when {
                loadError != null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Could not render PDF preview",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = loadError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Button(onClick = onSavePdf) {
                            Text("Save PDF Anyway")
                        }
                    }
                }

                pageCount == 0 -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "Preparing statement pages...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                else -> {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val targetPageWidth = maxWidth * zoomScale
                        val horizontalScrollState = rememberScrollState()

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(
                                    state = horizontalScrollState,
                                    enabled = zoomScale > 1.02f
                                )
                        ) {
                            LazyColumn(
                                state = listState,
                                flingBehavior = silkyFling,
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 12.dp,
                                    bottom = 44.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier
                                    .width(targetPageWidth)
                                    .fillMaxHeight()
                                    .nestedScroll(smoothScroll)
                                    .testTag("pdf_viewer_page_list")
                            ) {
                                items(
                                    count = pageCount,
                                    key = { index -> index }
                                ) { pageIndex ->
                                    LaunchedEffect(pageIndex, renderer, desiredRenderWidth) {
                                        val pdfRenderer = renderer ?: return@LaunchedEffect
                                        if (!isDisposed && (pageRenderWidths[pageIndex] ?: 0) < desiredRenderWidth) {
                                            withContext(Dispatchers.IO) {
                                                val bmp = renderMutex.withLock {
                                                    if (isDisposed || (pageRenderWidths[pageIndex] ?: 0) >= desiredRenderWidth) {
                                                        null
                                                    } else {
                                                        renderPageBitmap(pdfRenderer, pageIndex, targetWidth = desiredRenderWidth)
                                                    }
                                                }
                                                if (bmp != null && !isDisposed) {
                                                    withContext(Dispatchers.Main) {
                                                        if (!isDisposed) {
                                                            pageBitmaps[pageIndex] = bmp.asImageBitmap()
                                                            pageRenderWidths[pageIndex] = desiredRenderWidth
                                                            if (pageCount > 8) {
                                                                val stalePages = pageBitmaps.keys.filter {
                                                                    kotlin.math.abs(it - pageIndex) > 4
                                                                }
                                                                for (staleIdx in stalePages) {
                                                                    pageBitmaps.remove(staleIdx)
                                                                    pageRenderWidths.remove(staleIdx)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    val pageImg = pageBitmaps[pageIndex]
                                    Surface(
                                        color = Color.White,
                                        shape = RoundedCornerShape(8.dp),
                                        shadowElevation = 4.dp,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(A4_ASPECT_RATIO)
                                    ) {
                                        if (pageImg != null) {
                                            Image(
                                                bitmap = pageImg,
                                                contentDescription = "PDF Statement Page ${pageIndex + 1} of $pageCount",
                                                contentScale = ContentScale.FillBounds,
                                                filterQuality = FilterQuality.High,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (pageCount > 0) {
                            Surface(
                                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.85f),
                                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 10.dp)
                            ) {
                                Text(
                                    text = "Page $currentPageDisplay of $pageCount",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun renderPageBitmap(
    pdfRenderer: PdfRenderer,
    pageIndex: Int,
    targetWidth: Int,
): Bitmap? {
    return runCatching {
        if (pageIndex < 0 || pageIndex >= pdfRenderer.pageCount) return null
        val page = pdfRenderer.openPage(pageIndex)
        try {
            val ratio = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
            val targetHeight = (targetWidth * ratio).roundToInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        } finally {
            runCatching { page.close() }
        }
    }.getOrNull()
}
