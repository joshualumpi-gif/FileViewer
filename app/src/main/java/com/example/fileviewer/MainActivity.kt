package com.example.fileviewer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.example.fileviewer.ui.FileScreen
import com.example.fileviewer.ui.theme.FileViewerTheme

// WICHTIG: ": ImageLoaderFactory" hinzufügen
class MainActivity : ComponentActivity(), ImageLoaderFactory {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            FileViewerTheme {
                FileScreen()
            }
        }
    }

    // HIER IST DIE NEUE FUNKTION:
    // Sie bringt Coil bei, wie man Video-Frames liest.
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}