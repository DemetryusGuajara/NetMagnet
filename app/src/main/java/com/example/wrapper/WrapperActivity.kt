package com.example.wrapper

import android.app.ActivityManager
import android.graphics.BitmapFactory
import android.media.session.MediaSession
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.NetMagnetApp
import kotlinx.coroutines.launch
import java.io.File

class WrapperActivity : ComponentActivity() {

    companion object {
        const val EXTRA_APP_ID = "com.example.netmagnet.EXTRA_APP_ID"
        const val EXTRA_INITIAL_URL = "com.example.netmagnet.EXTRA_INITIAL_URL"
        const val EXTRA_INITIAL_NAME = "com.example.netmagnet.EXTRA_INITIAL_NAME"
    }

    private val viewModel: WrapperViewModel by viewModels()
    private var mediaSession: MediaSession? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appId = intent.getStringExtra(EXTRA_APP_ID)
            ?: intent.data?.lastPathSegment
            ?: "default_app"
        val initialUrl = intent.getStringExtra(EXTRA_INITIAL_URL)
        val initialName = intent.getStringExtra(EXTRA_INITIAL_NAME)

        // Setup MediaSession for background audio playback
        try {
            mediaSession = MediaSession(this, "NetMagnetAudio").apply {
                setCallback(object : MediaSession.Callback() {
                    override fun onPlay() {}
                    override fun onPause() {}
                })
                isActive = true
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        viewModel.init(appId, initialUrl, initialName)

        // Observe WebApp to set TaskDescription with custom icon and name for Recent Apps / Split-Screen!
        lifecycleScope.launch {
            viewModel.webApp.collect { app ->
                if (app != null) {
                    setRecentAppsTaskDescription(app.name, app.iconPath)
                }
            }
        }

        setContent {
            WrapperScreen(
                viewModel = viewModel,
                onNavigateBackToHub = { finish() }
            )
        }
    }

    private fun setRecentAppsTaskDescription(title: String, iconPath: String?) {
        try {
            val iconBitmap = if (!iconPath.isNullOrBlank() && File(iconPath).exists()) {
                BitmapFactory.decodeFile(iconPath)
            } else null

            @Suppress("DEPRECATION")
            setTaskDescription(ActivityManager.TaskDescription(title, iconBitmap))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaSession?.release()
    }
}
