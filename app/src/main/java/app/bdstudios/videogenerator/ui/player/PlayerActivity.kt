package app.bdstudios.videogenerator.ui.player

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.net.toUri
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.ui.BdHeader
import app.bdstudios.videogenerator.ui.theme.BdTheme
import app.bdstudios.videogenerator.ui.theme.bd
import java.io.File

/** Plays one finished video from the app's own folder. */
class PlayerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra(EXTRA_PATH)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val app = application as BdApp
        setContent {
            val mode by app.settings.theme.collectAsStateWithLifecycle()
            BdTheme(mode) {
                val player = androidx.compose.runtime.remember {
                    ExoPlayer.Builder(this).build().apply {
                        setMediaItem(MediaItem.fromUri(File(path.orEmpty()).toUri()))
                        prepare()
                        playWhenReady = true
                        repeatMode = ExoPlayer.REPEAT_MODE_ONE
                    }
                }
                DisposableEffect(Unit) {
                    onDispose {
                        player.release()
                    }
                }
                Column(Modifier.fillMaxSize().background(Color.Black)) {
                    Column(Modifier.background(bd.page)) {
                        BdHeader(title = title.ifBlank { "Video" }, showBack = true, onBack = { finish() })
                    }
                    AndroidView(
                        factory = { context ->
                            PlayerView(context).apply {
                                this.player = player
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                useController = true
                                setShowNextButton(false)
                                setShowPreviousButton(false)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    companion object {
        private const val EXTRA_PATH = "path"
        private const val EXTRA_TITLE = "title"

        fun intent(context: Context, path: String, title: String) = Intent(context, PlayerActivity::class.java)
            .putExtra(EXTRA_PATH, path)
            .putExtra(EXTRA_TITLE, title)
    }
}

