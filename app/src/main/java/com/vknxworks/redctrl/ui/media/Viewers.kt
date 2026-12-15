package com.vknxworks.redctrl.ui.media

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Image
import com.vknxworks.redctrl.ui.LocalEgg
import com.vknxworks.redctrl.ui.copy
import com.vknxworks.redctrl.ui.lock.AppLock
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.openUrl
import com.vknxworks.redctrl.ui.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The full-screen picture viewer: swipe through a gallery, pinch to zoom up to 8×, double-tap, captions, save a
 * copy, copy the link, open in the browser. Pinching out past the whole picture sets off the easter egg.
 */
@Composable
fun ImagesScreen(key: String) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val egg = LocalEgg.current
    val eggText = stringResource(R.string.egg_smaller)
    val (images, start) = remember(key) { c.galleries[key] ?: (emptyList<Image>() to 0) }
    if (images.isEmpty()) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    val pager = rememberPagerState(initialPage = start.coerceIn(0, images.size - 1)) { images.size }
    var chrome by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    val saving = c.savingData()
    fun urlOf(img: Image) = if (saving) img.forWidth(1080) else img.url.ifEmpty { img.forWidth(4000) }
    var saveUrl by remember { mutableStateOf("") }
    val saveDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/*")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val u = saveUrl
        c.appScope.launch {
            val ok = runCatching {
                val b = c.images.bytes(u) ?: error("no picture")
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "w")?.use { it.write(b) } ?: error("no stream") }
            }.isSuccess
            withContext(Dispatchers.Main) { toast(context, if (ok) R.string.saved else R.string.couldnt_save) }
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = !zoomed, key = { it }) { i ->
            ZoomImage(urlOf(images[i]), onTap = { chrome = !chrome }, onZoomed = { if (i == pager.currentPage) zoomed = it }, onEgg = { egg?.fire(eggText) })
        }
        if (chrome) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.Outlined.Close, stringResource(R.string.close)) { nav.back() }
                Text(if (images.size > 1) "${pager.currentPage + 1} / ${images.size}" else "", color = Color.White, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(start = 12.dp))
                val cur = images[pager.currentPage]
                RoundButton(Icons.Outlined.ContentCopy, stringResource(R.string.copy_link)) { copy(context, cur.url.ifEmpty { cur.forWidth(4000) }) }
                Spacer(Modifier.width(8.dp))
                RoundButton(Icons.AutoMirrored.Outlined.OpenInNew, stringResource(R.string.open_in_browser)) { openUrl(context, cur.url.ifEmpty { cur.forWidth(4000) }) }
                Spacer(Modifier.width(8.dp))
                RoundButton(Icons.Outlined.Download, stringResource(R.string.save_copy)) {
                    val u = cur.url.ifEmpty { cur.forWidth(4000) }
                    saveUrl = u
                    val name = u.substringBefore('?').substringAfterLast('/').takeIf { it.contains('.') } ?: "picture.jpg"
                    AppLock.expectReturn()
                    saveDoc.launch(name)
                }
            }
            val caption = images[pager.currentPage].caption
            if (caption.isNotEmpty()) {
                Text(
                    caption, color = Color.White, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(alpha = 0.5f)).navigationBarsPadding().padding(16.dp),
                )
            }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).pointerInput(Unit) { detectTapGestures { onClick() } },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(22.dp), tint = Color.White) }
}

/** One picture you can pinch (up to 8×), pan and double-tap; one finger swipes the pager while not zoomed. */
@Composable
private fun ZoomImage(url: String, onTap: () -> Unit, onZoomed: (Boolean) -> Unit, onEgg: () -> Unit) {
    val images = LocalContext.current.container.images
    var bmp by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) {
        val b = images.bitmap(url, 2160)
        if (b == null) failed = true else bmp = b.asImageBitmap()
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var eggShown by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(url) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { p ->
                        if (scale > 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            offset = (Offset(size.width / 2f, size.height / 2f) - p) * 1.5f
                        }
                        onZoomed(scale > 1.01f)
                    },
                )
            }
            .pointerInput(url) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var pinchedSmall = 1f
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || scale > 1.01f) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val raw = scale * zoom
                            if (raw < 1f) pinchedSmall *= zoom
                            val centroid = event.calculateCentroid()
                            val next = raw.coerceIn(1f, 8f)
                            val center = Offset(size.width / 2f, size.height / 2f)
                            offset = (offset + pan + (centroid - center) * (1 - next / scale)).let { o ->
                                val maxX = size.width * (next - 1) / 2f
                                val maxY = size.height * (next - 1) / 2f
                                Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
                            }
                            scale = next
                            if (scale <= 1.01f) offset = Offset.Zero
                            onZoomed(scale > 1.01f)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    if (pinchedSmall < 0.75f && !eggShown) {
                        eggShown = true
                        onEgg()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val b = bmp
        when {
            b != null -> Image(
                b, null, Modifier.fillMaxSize().graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
                contentScale = ContentScale.Fit,
            )
            failed -> Text(stringResource(R.string.picture_failed), color = Color.White)
            else -> CircularProgressIndicator(color = Color.White)
        }
    }
}

/** A video on the whole screen; back returns it to its post where it was. */
@Composable
fun VideoScreen(key: String, from: String) {
    val c = LocalContext.current.container
    val nav = LocalNavigator.current
    val video = remember(key) { c.videos[key] }
    if (video == null) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    val id = "full:$key"
    fun close() {
        c.players.handOver(id, from)
        nav.back()
    }
    BackHandler { close() }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        VideoInline(id, video, null, Modifier.fillMaxSize(), fullscreen = true)
        Box(Modifier.statusBarsPadding().padding(12.dp)) { RoundButton(Icons.Outlined.Close, stringResource(R.string.close)) { close() } }
    }
}
