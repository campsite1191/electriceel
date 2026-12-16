package com.liskovsoft.smartyoutubetv2.tv.ui.demo

import android.os.Bundle
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.Card
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import com.bumptech.glide.Glide

/**
 * Before/after demo (debug only): the Leanback video card (VideoCardPresenter + ComplexImageCardView,
 * ~1000 lines) as one Compose card. Same content: 16:9 thumbnail, duration badge, title, subtitle, focus ring.
 */
class VideoCardComposeDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(ComposeView(this).apply { setContent { DemoScreen() } })
    }
}

private data class DemoVideo(
    val title: String,
    val subtitle: String,
    val badge: String,
    val highlighted: Boolean = false,
    val thumbnailUrl: String,
)

private val demoVideos = listOf(
    DemoVideo(
        "Plants vs Zombies Music Video",
        "Plants vs. Zombies • 37M views • 17 years ago",
        "2:46",
        thumbnailUrl = "https://i.ytimg.com/vi/0N1_0SUGlDQ/hqdefault.jpg",
    ),
    DemoVideo(
        "Evolution of Dance",
        "judsonaurora • 22M views • 19 years ago",
        "6:08",
        thumbnailUrl = "https://i.ytimg.com/vi/dMH0bHeiRNg/hqdefault.jpg",
    ),
    DemoVideo(
        "Me at the zoo",
        "jawed • 388M views • 20 years ago",
        "0:19",
        thumbnailUrl = "https://i.ytimg.com/vi/jNQXAC9IVRw/hqdefault.jpg",
    ),
    DemoVideo(
        "Big Buck Bunny 4K 60fps HDR",
        "Blender • 12M views • 8 years ago",
        "9:56",
        thumbnailUrl = "https://i.ytimg.com/vi/aqz-KE-bpKQ/hqdefault.jpg",
    ),
    DemoVideo(
        "lofi hip hop radio — beats to relax/study to",
        "Lofi Girl",
        "LIVE",
        highlighted = true,
        thumbnailUrl = "https://i.ytimg.com/vi/jfKfPfyJRdk/hqdefault.jpg",
    ),
)

@Composable
private fun DemoScreen() {
    MaterialTheme(colorScheme = darkColorScheme(background = Color(0xFF0F0F0F))) {
        val focusRequester = remember { FocusRequester() }

        Column(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF0F0F0F))
                .padding(48.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                "Video card row — Compose (tv-material3) demo",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                contentPadding = PaddingValues(end = 48.dp),
            ) {
                items(demoVideos) { video ->
                    DemoVideoCard(
                        video = video,
                        modifier = when (video) {
                            demoVideos.first() -> Modifier.focusRequester(focusRequester)
                            else -> Modifier
                        },
                    )
                }
            }
        }

        LaunchedEffect(Unit) { focusRequester.requestFocus() }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun DemoVideoCard(video: DemoVideo, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }

    Card(
        onClick = {},
        modifier = modifier
            .width(320.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .border(
                width = if (focused) 3.dp else 0.dp,
                color = Color.White,
                shape = RoundedCornerShape(8.dp),
            ),
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                    .background(Color(0xFF272727)),
            ) {
                AndroidView(
                    factory = { context -> ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
                    update = { imageView ->
                        if (imageView.tag != video.thumbnailUrl) {
                            imageView.tag = video.thumbnailUrl
                            Glide.with(imageView).load(video.thumbnailUrl).centerCrop().into(imageView)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                Text(
                    video.badge,
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (video.highlighted) Color(0xFFCC0000) else Color.Black.copy(alpha = 0.8f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }

            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    video.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    video.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFAAAAAA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
