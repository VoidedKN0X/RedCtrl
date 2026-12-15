package com.vknxworks.redctrl.ui.media

import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Image
import com.vknxworks.redctrl.data.reddit.Video
import com.vknxworks.redctrl.ui.Fmt
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.nav.VideoRoute
import com.vknxworks.redctrl.ui.showImages
import com.vknxworks.redctrl.ui.theme.CtrlColors
import kotlinx.coroutines.delay

/** The width pictures are fetched at: smaller while saving data (RedCtrl for Linux's wanted_width). */
@Composable
fun wantedWidth(): Int {
    val c = LocalContext.current.container
    val s by c.settings.settings.collectAsStateWithLifecycle()
    return if (c.savingData(s)) 480 else 1080
}

/** Covers [content] (NSFW or spoiler) until tapped. */
@Composable
fun Covered(label: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var open by rememberSaveable(label) { mutableStateOf(label == null) }
    Box(modifier) {
        Box(if (open) Modifier else Modifier.blur(36.dp)) { content() }
        if (!open) {
            Box(
                Modifier.matchParentSize().background(CtrlColors.Surface.copy(alpha = 0.85f)).clickable { open = true },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(CtrlColors.Raised).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.VisibilityOff, null, Modifier.size(18.dp), tint = CtrlColors.Text)
                    Text(label ?: "", style = MaterialTheme.typography.labelLarge, color = CtrlColors.Text)
                }
            }
        }
    }
}

/** A picture at its own shape (within limits); a tap opens the viewer with [all] at [index]. */
@Composable
fun Picture(img: Image, all: List<Image>, index: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    val w = wantedWidth()
    Box(
        modifier.fillMaxWidth().aspectRatio(img.aspect.coerceIn(0.6f, 2.4f)).clip(RoundedCornerShape(16.dp)).background(CtrlColors.Raised)
            .clickable { showImages(context, nav, all, index) },
    ) {
        RemoteImage(img.forWidth(w), Modifier.fillMaxSize(), contentScale = if (img.aspect < 0.6f) ContentScale.Crop else ContentScale.Fit)
    }
}

/** A gallery: swipe through its pictures, with a counter. */
@Composable
fun Gallery(images: List<Image>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    val w = wantedWidth()
    val ratio = images.firstOrNull()?.aspect?.coerceIn(0.75f, 2.0f) ?: 1f
    val pager = rememberPagerState { images.size }
    Box(modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(16.dp)).background(CtrlColors.Raised)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { it }) { i ->
            Box(Modifier.fillMaxSize().clickable { showImages(context, nav, images, i) }) {
                RemoteImage(images[i].forWidth(w), Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
        Text(
            "${pager.currentPage + 1} / ${images.size}",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/**
 * A Reddit video in a post: its poster until tapped (videos never start by themselves), then the video with
 * play/pause, sound on/off, a seek bar and full screen.
 */
@Composable
fun VideoInline(id: String, video: Video, poster: String?, modifier: Modifier = Modifier, fullscreen: Boolean = false) {
    val context = LocalContext.current
    val c = context.container
    val hub = c.players
    val nav = LocalNavigator.current
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val active = hub.activeId == id
    val ratio = when {
        active && hub.aspect > 0f -> hub.aspect
        video.width > 0 && video.height > 0 -> video.width.toFloat() / video.height
        else -> 16f / 9f
    }
    DisposableEffect(id) { onDispose { hub.stop(id) } }
    var controls by remember { mutableStateOf(true) }
    LaunchedEffect(active, hub.playing) {
        while (active) {
            hub.tick()
            delay(400)
        }
    }
    LaunchedEffect(controls, hub.playing) {
        if (controls && hub.playing) {
            delay(3000)
            controls = false
        }
    }
    val frame = if (fullscreen) modifier.fillMaxSize() else modifier.fillMaxWidth().aspectRatio(ratio.coerceIn(0.56f, 2.4f)).clip(RoundedCornerShape(16.dp))
    Box(frame.background(Color.Black), contentAlignment = Alignment.Center) {
        if (active) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AndroidView(
                    factory = { ctx -> TextureView(ctx).also { hub.attach(id, it) } },
                    modifier = Modifier.fillMaxWidth().aspectRatio(ratio.coerceIn(0.3f, 4f), matchHeightConstraintsFirst = fullscreen && ratio < 1f),
                    onRelease = { hub.detach(it) },
                )
            }
            Box(Modifier.fillMaxSize().clickable { controls = !controls })
            if (hub.buffering) CircularProgressIndicator(Modifier.size(36.dp), color = Color.White, strokeWidth = 3.dp)
            hub.error?.let { e ->
                Text(stringResource(R.string.video_failed) + " ($e)", color = Color.White, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(16.dp))
            }
            if (controls) {
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 8.dp)) {
                    val dur = hub.duration.coerceAtLeast(1)
                    Slider(
                        value = (hub.position.toFloat() / dur).coerceIn(0f, 1f),
                        onValueChange = { hub.seek((it * dur).toLong()) },
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = CtrlColors.Accent, inactiveTrackColor = Color.White.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VideoButton(if (hub.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, stringResource(if (hub.playing) R.string.pause else R.string.play)) { hub.toggle() }
                        Text("${Fmt.clock(hub.position)} / ${Fmt.clock(hub.duration)}", color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f).padding(start = 6.dp))
                        VideoButton(if (hub.muted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp, stringResource(R.string.sound)) { hub.toggleMute() }
                        if (!fullscreen) {
                            VideoButton(Icons.Outlined.Fullscreen, stringResource(R.string.full_screen)) {
                                val key = java.util.UUID.randomUUID().toString()
                                c.videos[key] = video
                                hub.handOver(id, "full:$key")
                                nav.navigate(VideoRoute(key, id))
                            }
                        }
                    }
                }
            }
        } else {
            if (poster != null) RemoteImage(poster, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            Box(
                Modifier.fillMaxSize().clickable { hub.play(id, video, s.muteVideos, s.loopVideos, c.savingData(s)) },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.PlayArrow, stringResource(R.string.play), Modifier.size(36.dp), tint = Color.White)
                }
                if (video.duration > 0) {
                    Text(
                        Fmt.clock(video.duration * 1000),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(24.dp), tint = Color.White)
    }
}
